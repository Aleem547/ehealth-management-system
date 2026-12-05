package com.aleem.ehealth.appointment;

import com.aleem.ehealth.audit.AuditAction;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.doctor.DoctorService;
import com.aleem.ehealth.patient.Patient;
import com.aleem.ehealth.patient.PatientService;
import com.aleem.ehealth.security.AccessGuard;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AppointmentService {

    private final AppointmentRepository appointments;
    private final PatientService patientService;
    private final DoctorService doctorService;
    private final AccessGuard accessGuard;

    public AppointmentService(AppointmentRepository appointments,
                              PatientService patientService,
                              DoctorService doctorService,
                              AccessGuard accessGuard) {
        this.appointments = appointments;
        this.patientService = patientService;
        this.doctorService = doctorService;
        this.accessGuard = accessGuard;
    }

    @Transactional
    public Appointment book(BookAppointmentRequest request) {
        accessGuard.requireCanBookFor(request.patientId());

        Patient patient = patientService.get(request.patientId());
        Doctor doctor = doctorService.get(request.doctorId());

        Instant startsAt = request.startsAt();
        Instant endsAt = startsAt.plus(Duration.ofMinutes(request.durationMinutes()));

        // We don't check for clashes ourselves. The database constraint does it,
        // which also covers two people booking the same slot at the same moment.
        // saveAndFlush sends the insert right away, so a clash surfaces here.
        try {
            return appointments.saveAndFlush(
                    new Appointment(patient, doctor, startsAt, endsAt, request.reason()));
        } catch (DataIntegrityViolationException clash) {
            throw new ConflictException(
                    "Dr. " + doctor.getLastName() + " already has an appointment at that time");
        }
    }

    @Transactional
    public Appointment cancel(Long id) {
        Appointment appointment = find(id);
        accessGuard.requireCanCancel(appointment);
        appointment.cancel();
        return appointment;
    }

    @Transactional
    public Appointment complete(Long id) {
        Appointment appointment = find(id);
        accessGuard.requireCanComplete(appointment);
        appointment.complete();
        return appointment;
    }

    public Appointment view(Long id) {
        Appointment appointment = find(id);
        accessGuard.requireCanView(appointment);
        return appointment;
    }

    public List<Appointment> doctorSchedule(Long doctorId, Instant from, Instant to) {
        accessGuard.requireCanViewSchedule(doctorId);
        if (!to.isAfter(from)) {
            throw new IllegalArgumentException("'to' must be after 'from'");
        }
        // Cap the window so nobody can ask for ten years of appointments in one request
        if (Duration.between(from, to).toDays() > 31) {
            throw new IllegalArgumentException("A schedule can cover at most 31 days");
        }
        doctorService.get(doctorId); // a clear 404 if the doctor doesn't exist
        return appointments.findByDoctorIdAndStartsAtBetweenOrderByStartsAt(doctorId, from, to);
    }

    public Page<Appointment> patientHistory(Long patientId, Pageable pageable) {
        accessGuard.requireCanViewPatient(patientId, AuditAction.VIEW_PATIENT_HISTORY);
        patientService.get(patientId);
        return appointments.findByPatientIdOrderByStartsAtDesc(patientId, pageable);
    }

    private Appointment find(Long id) {
        return appointments.findWithPeopleById(id)
                .orElseThrow(() -> new NotFoundException("Appointment " + id + " not found"));
    }
}