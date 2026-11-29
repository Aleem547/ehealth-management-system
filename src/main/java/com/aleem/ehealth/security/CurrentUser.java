package com.aleem.ehealth.security;

import com.aleem.ehealth.account.Role;

import java.util.Objects;

// Who is making this request, read from their token
public record CurrentUser(Long accountId, Role role, Long doctorId, Long patientId) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isDoctor(Long id) {
        return role == Role.DOCTOR && Objects.equals(doctorId, id);
    }

    public boolean isPatient(Long id) {
        return role == Role.PATIENT && Objects.equals(patientId, id);
    }
}