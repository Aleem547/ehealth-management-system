package com.aleem.ehealth.appointment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // Every appointment response shows the patient's and doctor's names,
    // so we fetch both in the same query instead of one query each.
    @EntityGraph(attributePaths = {"patient", "doctor"})
    Optional<Appointment> findWithPeopleById(Long id);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    List<Appointment> findByDoctorIdAndStartsAtBetweenOrderByStartsAt(
            Long doctorId, Instant from, Instant to);

    @EntityGraph(attributePaths = {"patient", "doctor"})
    Page<Appointment> findByPatientIdOrderByStartsAtDesc(Long patientId, Pageable pageable);

    // "Has this patient ever had an appointment with this doctor?"
    // A patient's past visits, newest first, with their doctors in the same query
    @EntityGraph(attributePaths = {"doctor"})
    List<Appointment> findByPatientIdAndStatusOrderByStartsAtDesc(Long patientId, AppointmentStatus status);

    // Visits that start soon, for the reminder check
    @EntityGraph(attributePaths = {"patient", "doctor"})
    List<Appointment> findByStatusAndStartsAtBetween(AppointmentStatus status, Instant from, Instant to);

    // Spring turns "exists" into a query that stops at the first match.
    boolean existsByDoctorIdAndPatientId(Long doctorId, Long patientId);
}