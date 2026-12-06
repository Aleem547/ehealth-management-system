package com.aleem.ehealth.agent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

// A booking the agent has prepared but NOT made.
// The patient confirms it by sending these values to POST /api/appointments,
// which runs every normal check (AccessGuard, double-booking constraint).
public record BookingProposal(
        Long patientId,
        Long doctorId,
        String doctorName,
        Instant startsAt,
        int durationMinutes,
        LocalDate date,
        LocalTime time) {
}