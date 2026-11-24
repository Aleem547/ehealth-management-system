package com.aleem.ehealth.patient;

import java.time.LocalDate;
import java.time.Period;

public record PatientResponse(
        Long id,
        String firstName,
        String lastName,
        LocalDate dateOfBirth,
        int age,
        Gender gender,
        BloodGroup bloodGroup,
        String email,
        String phone,
        Address address) {

    public static PatientResponse from(Patient patient) {
        // Age is worked out on the fly, so it's never out of date
        int age = Period.between(patient.getDateOfBirth(), LocalDate.now()).getYears();
        return new PatientResponse(
                patient.getId(),
                patient.getFirstName(),
                patient.getLastName(),
                patient.getDateOfBirth(),
                age,
                patient.getGender(),
                patient.getBloodGroup(),
                patient.getEmail(),
                patient.getPhone(),
                patient.getAddress());
    }
}