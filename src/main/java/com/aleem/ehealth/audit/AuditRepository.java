package com.aleem.ehealth.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditRepository extends JpaRepository<AuditEntry, Long> {

    // Uses the (patient_id, occurred_at) index from the migration
    Page<AuditEntry> findByPatientIdOrderByOccurredAtDesc(Long patientId, Pageable pageable);

    Page<AuditEntry> findAllByOrderByOccurredAtDesc(Pageable pageable);
}