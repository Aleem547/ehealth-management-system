package com.aleem.ehealth.medical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

// What the doctor sends when finishing a visit. Lists may be empty, never missing lines' fields.
public record WriteRecordRequest(
        @Size(max = 500) String diagnosis,
        @NotBlank @Size(max = 4000) String notes,
        @Size(max = 500) String followUp,
        @Size(max = 20) List<@Valid Prescription> prescriptions,
        @Size(max = 30) List<@Valid Lab> labResults) {

    public record Prescription(
            @NotBlank @Size(max = 200) String medicine,
            @NotBlank @Size(max = 100) String dose,
            @NotBlank @Size(max = 100) String frequency,
            @NotBlank @Size(max = 100) String duration,
            @Size(max = 500) String instructions) {
    }

    public record Lab(
            @NotBlank @Size(max = 200) String testName,
            @NotBlank @Size(max = 200) String result,
            @Size(max = 50) String unit,
            @Size(max = 100) String referenceRange,
            // Not in the future: checked in MedicalRecordService against the hospital's date,
            // because @PastOrPresent would use the server's time zone (UTC on Render)
            @NotNull LocalDate takenOn) {
    }
}
