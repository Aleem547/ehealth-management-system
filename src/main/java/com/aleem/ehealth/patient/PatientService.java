package com.aleem.ehealth.patient;

import com.aleem.ehealth.audit.AuditAction;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import com.aleem.ehealth.security.AccessGuard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PatientService {

    private final PatientRepository patients;
    private final AccessGuard accessGuard;

    public PatientService(PatientRepository patients, AccessGuard accessGuard) {
        this.patients = patients;
        this.accessGuard = accessGuard;
    }

    // No access check here: an admin reaches this through the controller (admins only),
    // and a new patient reaches it through self-registration, before they have a token.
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

    // For the API: checks that the logged-in user may see this patient, and logs the look
    public Patient view(Long id) {
        accessGuard.requireCanViewPatient(id, AuditAction.VIEW_PATIENT_PROFILE);
        return get(id);
    }

    // For other services, which do their own access checks first
    public Patient get(Long id) {
        return patients.findById(id)
                .orElseThrow(() -> new NotFoundException("Patient " + id + " not found"));
    }

    public Page<Patient> list(Pageable pageable) {
        return patients.findAll(pageable);
    }
}