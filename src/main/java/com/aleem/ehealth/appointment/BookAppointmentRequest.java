package com.aleem.ehealth.appointment;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record BookAppointmentRequest(
        @NotNull Long patientId,
        @NotNull Long doctorId,
        @NotNull @Future Instant startsAt,
        @NotNull @Min(10) @Max(120) Integer durationMinutes,
        @Size(max = 500) String reason) {
}