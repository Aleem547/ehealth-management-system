package com.aleem.ehealth.doctor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    boolean existsByEmail(String email);

    Page<Doctor> findBySpecializationIgnoreCase(String specialization, Pageable pageable);
}