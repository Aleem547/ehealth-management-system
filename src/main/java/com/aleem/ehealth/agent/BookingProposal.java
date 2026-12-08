package com.aleem.ehealth.agent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

// A booking the agent has prepared but NOT made.
// The patient confirms it by sending these values to POST /api/appointments,
// or, when it replaces a visit, to POST /api/appointments/{id}/reschedule.
// Both run every normal check (AccessGuard, double-booking constraint).
public record BookingProposal(
        Long patientId,
        Long doctorId,
        String doctorName,
        Instant startsAt,
        int durationMinutes,
        LocalDate date,
        LocalTime time,
        // The visit this one moves, or null for a new booking
        Long replacesAppointmentId,
        Instant replacesStartsAt) {

    // A new booking that replaces nothing
    public BookingProposal(Long patientId, Long doctorId, String doctorName, Instant startsAt,
                           int durationMinutes, LocalDate date, LocalTime time) {
        this(patientId, doctorId, doctorName, startsAt, durationMinutes, date, time, null, null);
    }
}