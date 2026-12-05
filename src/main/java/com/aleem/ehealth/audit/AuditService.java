package com.aleem.ehealth.audit;

import com.aleem.ehealth.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditRepository entries;

    public AuditService(AuditRepository entries) {
        this.entries = entries;
    }

    // REQUIRES_NEW: the entry is saved in its own small transaction.
    // Two reasons:
    //  1. Denied attempts end in an exception, which rolls back the caller's work.
    //     The log entry must survive that rollback, or blocked snooping would leave no trace.
    //  2. Most callers run read-only transactions, which can't insert anything.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(CurrentUser user, AuditAction action, Long patientId, AuditOutcome outcome) {
        entries.save(new AuditEntry(user.accountId(), user.role(), action, patientId, outcome));
    }

    @Transactional(readOnly = true)
    public Page<AuditEntry> list(Long patientId, Pageable pageable) {
        if (patientId == null) {
            return entries.findAllByOrderByOccurredAtDesc(pageable);
        }
        return entries.findByPatientIdOrderByOccurredAtDesc(patientId, pageable);
    }
}