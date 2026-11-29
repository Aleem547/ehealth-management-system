package com.aleem.ehealth.auth;

import com.aleem.ehealth.patient.PatientRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        // @Valid checks every rule inside the patient details too
        @Valid @NotNull PatientRequest patient,
        // BCrypt only uses the first 72 bytes of a password,
        // so anything longer would be silently cut off
        @NotBlank @Size(min = 8, max = 72) String password) {
}