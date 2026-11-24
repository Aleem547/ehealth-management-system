package com.aleem.ehealth.patient;

import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PatientService {

    private final PatientRepository patients;

    public PatientService(PatientRepository patients) {
        this.patients = patients;
    }

    @Transactional
    public Patient register(PatientRequest request) {
        String email = request.email() == null ? null : request.email().trim().toLowerCase();
        if (email != null && patients.existsByEmail(email)) {
            throw new ConflictException("A patient with email " + email + " already exists");
        }

        Patient patient = new Patient(
                request.firstName().trim(),
                request.lastName().trim(),
                request.dateOfBirth(),
                request.gender(),
                request.phone().trim());
        patient.setBloodGroup(request.bloodGroup());
        patient.setEmail(email);
        patient.setAddress(request.address());

        return patients.save(patient);
    }

    public Patient get(Long id) {
        return patients.findById(id)
                .orElseThrow(() -> new NotFoundException("Patient " + id + " not found"));
    }

    public Page<Patient> list(Pageable pageable) {
        return patients.findAll(pageable);
    }
}