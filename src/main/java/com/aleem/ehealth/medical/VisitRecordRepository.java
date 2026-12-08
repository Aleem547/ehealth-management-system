package com.aleem.ehealth.medical;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface VisitRecordRepository extends JpaRepository<VisitRecord, Long> {

    boolean existsByAppointmentId(Long appointmentId);

    // The records of many visits in one query (their lines follow in batches, see VisitRecord)
    List<VisitRecord> findByAppointmentIdIn(Collection<Long> appointmentIds);
}
