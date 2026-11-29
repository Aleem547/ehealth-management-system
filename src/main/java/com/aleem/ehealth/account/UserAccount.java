package com.aleem.ehealth.account;

import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.patient.Patient;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "users")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    // Only ever a hash. The real password is never stored anywhere.
    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "doctor_id", unique = true)
    private Doctor doctor;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id", unique = true)
    private Patient patient;

    @Column(nullable = false)
    private boolean enabled = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected UserAccount() {
    }

    private UserAccount(String email, String passwordHash, Role role, Doctor doctor, Patient patient) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.doctor = doctor;
        this.patient = patient;
    }

    // One factory method per role, so an account can only ever be built
    // with the profile its role needs. The database checks the same rule.
    public static UserAccount admin(String email, String passwordHash) {
        return new UserAccount(email, passwordHash, Role.ADMIN, null, null);
    }

    public static UserAccount forDoctor(Doctor doctor, String passwordHash) {
        return new UserAccount(doctor.getEmail(), passwordHash, Role.DOCTOR, doctor, null);
    }

    public static UserAccount forPatient(Patient patient, String email, String passwordHash) {
        return new UserAccount(email, passwordHash, Role.PATIENT, null, patient);
    }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
    }

    public void disable() {
        this.enabled = false;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public Doctor getDoctor() { return doctor; }
    public Patient getPatient() { return patient; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }
}