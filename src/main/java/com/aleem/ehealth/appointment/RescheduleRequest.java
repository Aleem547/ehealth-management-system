package com.aleem.ehealth.appointment;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// The new time (and doctor) for a visit being moved. The patient and the reason stay the same.
public record RescheduleRequest(
        @NotNull Long doctorId,
        @NotNull @Future java.time.Instant startsAt,
        @NotNull @Min(10) @Max(120) Integer durationMinutes) {
}
