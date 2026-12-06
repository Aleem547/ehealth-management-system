package com.aleem.ehealth.doctor;

import com.aleem.ehealth.account.UserAccount;
import com.aleem.ehealth.account.UserAccountRepository;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class DoctorService {

    private final DoctorRepository doctors;
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(DoctorRepository doctors,
                         UserAccountRepository accounts,
                         PasswordEncoder passwordEncoder) {
        this.doctors = doctors;
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    // Creates the doctor's profile and their login together
    @Transactional
    public Doctor register(DoctorRequest request) {
        // Store emails in one form, so "Asha@Test.com" and "asha@test.com" count as the same
        String email = request.email().trim().toLowerCase();
        if (doctors.existsByEmail(email) || accounts.existsByEmail(email)) {
            throw new ConflictException("An account with email " + email + " already exists");
        }

        Doctor doctor = doctors.save(new Doctor(
                request.firstName().trim(),
                request.lastName().trim(),
                request.specialization().trim(),
                email,
                request.phone()));
        accounts.save(UserAccount.forDoctor(doctor, passwordEncoder.encode(request.password())));
        return doctor;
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

    // Matches part of a first name, last name or specialization, at most 10 doctors
    public List<Doctor> search(String text) {
        return doctors.search(text.trim(), PageRequest.of(0, 10));
    }
}