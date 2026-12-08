package com.aleem.ehealth.medical;

import com.aleem.ehealth.appointment.Appointment;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

// One past visit: when, with whom, and the doctor's record (null if none was written)
public record MedicalRecordResponse(
        Long appointmentId,
        Instant startsAt,
        Long doctorId,
        String doctorName,
        String specialization,
        String reason,
        VisitNotes record) {

    public record VisitNotes(
            String diagnosis,
            String notes,
            String followUp,
            Instant writtenAt,
            List<Prescription> prescriptions,
            List<Lab> labResults) {
    }

    public record Prescription(String medicine, String dose, String frequency, String duration, String instructions) {
    }

    public record Lab(String testName, String result, String unit, String referenceRange, LocalDate takenOn) {
    }

    public static MedicalRecordResponse from(Appointment visit, VisitRecord record) {
        var doctor = visit.getDoctor();
        return new MedicalRecordResponse(
                visit.getId(),
                visit.getStartsAt(),
                doctor.getId(),
                "Dr. " + doctor.getFirstName() + " " + doctor.getLastName(),
                doctor.getSpecialization(),
                visit.getReason(),
                record == null ? null : new VisitNotes(
                        record.getDiagnosis(),
                        record.getNotes(),
                        record.getFollowUp(),
                        record.getCreatedAt(),
                        record.getPrescriptions().stream()
                                .map(p -> new Prescription(p.getMedicine(), p.getDose(), p.getFrequency(),
                                        p.getDuration(), p.getInstructions()))
                                .toList(),
                        record.getLabResults().stream()
                                .map(l -> new Lab(l.getTestName(), l.getResult(), l.getUnit(),
                                        l.getReferenceRange(), l.getTakenOn()))
                                .toList()));
    }
}
