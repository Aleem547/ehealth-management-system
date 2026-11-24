package com.aleem.ehealth.appointment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    // A doctor's schedule for a time window, such as one day or one week.
    // The schedule screen shows patient names, so we load each patient
    // in the same query instead of one extra query per appointment.
    @EntityGraph(attributePaths = "patient")
    List<Appointment> findByDoctorIdAndStartsAtBetweenOrderByStartsAt(
            Long doctorId, Instant from, Instant to);

    // A patient's history, newest first, one page at a time.
    @EntityGraph(attributePaths = "doctor")
    Page<Appointment> findByPatientIdOrderByStartsAtDesc(Long patientId, Pageable pageable);
}