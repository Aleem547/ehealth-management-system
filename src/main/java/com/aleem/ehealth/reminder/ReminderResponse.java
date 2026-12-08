package com.aleem.ehealth.reminder;

import java.time.Instant;

public record ReminderResponse(
        Long id,
        Long appointmentId,
        String doctorName,
        Instant startsAt,
        ReminderKind kind,
        String message,
        Instant createdAt,
        boolean read) {

    public static ReminderResponse from(Reminder reminder) {
        var visit = reminder.getAppointment();
        var doctor = visit.getDoctor();
        return new ReminderResponse(
                reminder.getId(),
                visit.getId(),
                "Dr. " + doctor.getFirstName() + " " + doctor.getLastName(),
                visit.getStartsAt(),
                reminder.getKind(),
                reminder.getMessage(),
                reminder.getCreatedAt(),
                reminder.getReadAt() != null);
    }
}
