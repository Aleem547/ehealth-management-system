package com.aleem.ehealth.doctor;

import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DoctorService {

    private final DoctorRepository doctors;

    public DoctorService(DoctorRepository doctors) {
        this.doctors = doctors;
    }

    @Transactional
    public Doctor register(DoctorRequest request) {
        // Store emails in one form, so "Asha@Test.com" and "asha@test.com" count as the same
        String email = request.email().trim().toLowerCase();
        if (doctors.existsByEmail(email)) {
            throw new ConflictException("A doctor with email " + email + " already exists");
        }
        return doctors.save(new Doctor(
                request.firstName().trim(),
                request.lastName().trim(),
                request.specialization().trim(),
                email,
                request.phone()));
    }

    public Doctor get(Long id) {
        return doctors.findById(id)
                .orElseThrow(() -> new NotFoundException("Doctor " + id + " not found"));
    }

    public Page<Doctor> list(String specialization, Pageable pageable) {
        if (specialization == null || specialization.isBlank()) {
            return doctors.findAll(pageable);
        }
        return doctors.findBySpecializationIgnoreCase(specialization.trim(), pageable);
    }
}