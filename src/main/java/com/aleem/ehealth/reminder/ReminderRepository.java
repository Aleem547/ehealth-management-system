package com.aleem.ehealth.reminder;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface ReminderRepository extends JpaRepository<Reminder, Long> {

    // The newest 30 for the bell, with each visit's doctor in the same query
    @EntityGraph(attributePaths = {"appointment", "appointment.doctor"})
    List<Reminder> findTop30ByPatientIdOrderByCreatedAtDesc(Long patientId);

    boolean existsByAppointmentIdAndKindAndCreatedAtAfter(Long appointmentId, ReminderKind kind, Instant after);

    // Which of these visits already have an automatic reminder: one query for the whole batch
    @Query("""
            SELECT r.appointment.id FROM Reminder r
            WHERE r.kind = com.aleem.ehealth.reminder.ReminderKind.AUTO AND r.appointment.id IN :ids
            """)
    Set<Long> findRemindedAppointmentIds(@Param("ids") List<Long> ids);
}
