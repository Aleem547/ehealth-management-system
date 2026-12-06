package com.aleem.ehealth.doctor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    boolean existsByEmail(String email);

    Page<Doctor> findBySpecializationIgnoreCase(String specialization, Pageable pageable);

    // "Rao", "vikram" or "derma" all find Dr. Vikram Rao (Dermatology).
    // The text is a bound parameter, so it can never change the query itself.
    @Query("""
            SELECT d FROM Doctor d
            WHERE lower(d.firstName) LIKE lower(concat('%', :text, '%'))
               OR lower(d.lastName) LIKE lower(concat('%', :text, '%'))
               OR lower(d.specialization) LIKE lower(concat('%', :text, '%'))
            ORDER BY d.lastName
            """)
    List<Doctor> search(@Param("text") String text, Pageable pageable);
}