package com.aleem.ehealth.doctor;

public record DoctorResponse(
        Long id,
        String firstName,
        String lastName,
        String specialization,
        String email,
        String phone) {

    public static DoctorResponse from(Doctor doctor) {
        return new DoctorResponse(
                doctor.getId(),
                doctor.getFirstName(),
                doctor.getLastName(),
                doctor.getSpecialization(),
                doctor.getEmail(),
                doctor.getPhone());
    }
}