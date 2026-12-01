package com.aleem.ehealth.auth;

import com.aleem.ehealth.account.Role;

// doctorId / patientId tell the frontend (and our tests) whose account this is.
// Only one of them is set, depending on the role; the other is null.
public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        Role role,
        Long doctorId,
        Long patientId) {
}