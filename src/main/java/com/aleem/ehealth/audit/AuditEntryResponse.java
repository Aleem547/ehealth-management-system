package com.aleem.ehealth.audit;

import com.aleem.ehealth.account.Role;

import java.time.Instant;

public record AuditEntryResponse(
        Long id,
        Instant occurredAt,
        Long accountId,
        Role role,
        AuditAction action,
        Long patientId,
        AuditOutcome outcome) {

    public static AuditEntryResponse from(AuditEntry entry) {
        return new AuditEntryResponse(
                entry.getId(),
                entry.getOccurredAt(),
                entry.getAccountId(),
                entry.getRole(),
                entry.getAction(),
                entry.getPatientId(),
                entry.getOutcome());
    }
}