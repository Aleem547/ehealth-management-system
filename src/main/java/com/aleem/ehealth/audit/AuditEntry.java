package com.aleem.ehealth.audit;

import com.aleem.ehealth.account.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

// @Immutable: Hibernate never sends an UPDATE for this entity.
// The database trigger blocks changes too, so the rule holds at both levels.
@Entity
@Immutable
@Table(name = "audit_log")
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant occurredAt;

    // Plain ids instead of links to other entities: writing a log entry
    // should never need to load a user or a patient from the database
    @Column(nullable = false)
    private Long accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private AuditAction action;

    private Long patientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AuditOutcome outcome;

    protected AuditEntry() {
    }

    public AuditEntry(Long accountId, Role role, AuditAction action, Long patientId, AuditOutcome outcome) {
        this.accountId = accountId;
        this.role = role;
        this.action = action;
        this.patientId = patientId;
        this.outcome = outcome;
    }

    public Long getId() { return id; }
    public Instant getOccurredAt() { return occurredAt; }
    public Long getAccountId() { return accountId; }
    public Role getRole() { return role; }
    public AuditAction getAction() { return action; }
    public Long getPatientId() { return patientId; }
    public AuditOutcome getOutcome() { return outcome; }
}