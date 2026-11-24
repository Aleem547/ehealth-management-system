package com.aleem.ehealth.appointment;

import java.time.Instant;

public record AppointmentResponse(
        Long id,
        Long patientId,
        String patientName,
        Long doctorId,
        String doctorName,
        Instant startsAt,
        Instant endsAt,
        AppointmentStatus status,
        String reason) {

    public static AppointmentResponse from(Appointment appointment) {
        var patient = appointment.getPatient();
        var doctor = appointment.getDoctor();
        return new AppointmentResponse(
                appointment.getId(),
                patient.getId(),
                patient.getFirstName() + " " + patient.getLastName(),
                doctor.getId(),
                "Dr. " + doctor.getFirstName() + " " + doctor.getLastName(),
                appointment.getStartsAt(),
                appointment.getEndsAt(),
                appointment.getStatus(),
                appointment.getReason());
    }
}