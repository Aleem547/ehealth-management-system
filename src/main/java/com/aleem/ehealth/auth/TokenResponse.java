package com.aleem.ehealth.auth;

import com.aleem.ehealth.account.Role;

public record TokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        Role role) {
}