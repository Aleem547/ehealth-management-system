package com.aleem.ehealth.medical;

import com.aleem.ehealth.appointment.Appointment;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.appointment.AppointmentStatus;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.audit.AuditAction;
import com.aleem.ehealth.audit.AuditOutcome;
import com.aleem.ehealth.audit.AuditService;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import com.aleem.ehealth.patient.PatientService;
import com.aleem.ehealth.security.AccessGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class MedicalRecordService {

    private final AppointmentRepository appointments;
    private final VisitRecordRepository records;
    private final PatientService patientService;
    private final AccessGuard accessGuard;
    private final AuditService auditService;
    private final ClinicHours hours;
    private final Clock clock;

    public MedicalRecordService(AppointmentRepository appointments,
                                VisitRecordRepository records,
                                PatientService patientService,
                                AccessGuard accessGuard,
                                AuditService auditService,
                                ClinicHours hours,
                                Clock clock) {
        this.appointments = appointments;
        this.records = records;
        this.patientService = patientService;
        this.accessGuard = accessGuard;
        this.auditService = auditService;
        this.hours = hours;
        this.clock = clock;
    }

    // The doctor finishes a visit: the record is saved and the appointment marked completed,
    // together or not at all (one transaction)
    @Transactional
    public MedicalRecordResponse write(Long appointmentId, WriteRecordRequest request) {
        Appointment visit = appointments.findWithPeopleById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment " + appointmentId + " not found"));
        accessGuard.requireCanWriteRecord(visit);

        if (visit.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ConflictException("A cancelled appointment can't have a medical record");
        }
        // Notes describe a visit that happened: not one that is still in the future
        if (visit.getStartsAt().isAfter(clock.instant())) {
            throw new ConflictException("This visit hasn't started yet, so it can't be finished");
        }
        if (records.existsByAppointmentId(appointmentId)) {
            throw new ConflictException("This visit already has a medical record, and records can't be changed");
        }
        // "Today" is the hospital's date in India, whatever time zone the server runs in
        LocalDate hospitalToday = LocalDate.now(clock.withZone(hours.zone()));
        for (WriteRecordRequest.Lab lab : orEmpty(request.labResults())) {
            if (lab.takenOn().isAfter(hospitalToday)) {
                throw new IllegalArgumentException("A lab result can't be dated in the future");
            }
        }
        // A doctor may have pressed "Mark completed" earlier: the record can still be written
        if (visit.getStatus() == AppointmentStatus.SCHEDULED) {
            visit.complete();
        }

        VisitRecord record = new VisitRecord(visit, blankToNull(request.diagnosis()),
                request.notes().trim(), blankToNull(request.followUp()));
        for (WriteRecordRequest.Prescription line : orEmpty(request.prescriptions())) {
            record.addPrescription(line.medicine().trim(), line.dose().trim(), line.frequency().trim(),
                    line.duration().trim(), blankToNull(line.instructions()));
        }
        for (WriteRecordRequest.Lab lab : orEmpty(request.labResults())) {
            record.addLabResult(new LabResultData(lab.testName().trim(), lab.result().trim(),
                    blankToNull(lab.unit()), blankToNull(lab.referenceRange()), lab.takenOn()));
        }
        records.save(record);

        auditService.record(accessGuard.currentUser(), AuditAction.WRITE_MEDICAL_RECORD,
                visit.getPatient().getId(), AuditOutcome.ALLOWED);
        return MedicalRecordResponse.from(visit, record);
    }

    // Every completed visit of a patient, newest first, each with its record if one was written.
    // Three queries however many visits: the visits, their records, and the records' lines in batches.
    public List<MedicalRecordResponse> history(Long patientId) {
        accessGuard.requireCanViewPatient(patientId, AuditAction.VIEW_MEDICAL_RECORDS);
        patientService.get(patientId); // a clear 404 if the patient doesn't exist

        List<Appointment> visits =
                appointments.findByPatientIdAndStatusOrderByStartsAtDesc(patientId, AppointmentStatus.COMPLETED);
        if (visits.isEmpty()) {
            return List.of();
        }
        Map<Long, VisitRecord> recordByVisit = records
                .findByAppointmentIdIn(visits.stream().map(Appointment::getId).toList())
                .stream()
                .collect(Collectors.toMap(r -> r.getAppointment().getId(), Function.identity()));

        return visits.stream()
                .map(visit -> MedicalRecordResponse.from(visit, recordByVisit.get(visit.getId())))
                .toList();
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
