package com.aleem.ehealth.doctor;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DoctorRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Size(max = 100) String specialization,
        @NotBlank @Email String email,
        @Size(max = 20) String phone,
        // The doctor's first password, set by the admin
        @NotBlank @Size(min = 8, max = 72) String password) {
}