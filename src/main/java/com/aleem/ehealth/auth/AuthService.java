package com.aleem.ehealth.auth;

import com.aleem.ehealth.account.UserAccount;
import com.aleem.ehealth.account.UserAccountRepository;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.patient.Patient;
import com.aleem.ehealth.patient.PatientService;
import com.aleem.ehealth.security.JwtProperties;
import com.aleem.ehealth.security.TokenService;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthService {

    private final UserAccountRepository accounts;
    private final PatientService patientService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final JwtProperties jwtProperties;

    // A real hash of a throwaway password, used when the email doesn't exist
    private final String dummyHash;

    public AuthService(UserAccountRepository accounts,
                       PatientService patientService,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService,
                       JwtProperties jwtProperties) {
        this.accounts = accounts;
        this.patientService = patientService;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.jwtProperties = jwtProperties;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        Optional<UserAccount> account = accounts.findByEmail(email);

        // Always run one password check, even for an unknown email.
        // Otherwise "no such user" would answer faster than "wrong password",
        // and an attacker could time the responses to find out which emails exist.
        String hashToCheck = account.map(UserAccount::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCheck);

        if (account.isEmpty() || !passwordMatches || !account.get().isEnabled()) {
            // Same message for every failure, so it never reveals which part was wrong
            throw new BadCredentialsException("Wrong email or password");
        }
        return tokenFor(account.get());
    }

    // Creates the patient profile and the login together.
    // If either part fails, the transaction undoes both.
    @Transactional
    public TokenResponse register(RegisterRequest request) {
        String email = request.patient().email();
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("An email is required to create an account");
        }
        if (accounts.existsByEmail(email.trim().toLowerCase())) {
            throw new ConflictException("An account with this email already exists");
        }

        Patient patient = patientService.register(request.patient());
        UserAccount account = accounts.save(UserAccount.forPatient(
                patient, patient.getEmail(), passwordEncoder.encode(request.password())));

        // Hand back a token right away, so the new patient is already logged in
        return tokenFor(account);
    }

    private TokenResponse tokenFor(UserAccount account) {
        Long doctorId = account.getDoctor() == null ? null : account.getDoctor().getId();
        Long patientId = account.getPatient() == null ? null : account.getPatient().getId();
        return new TokenResponse(
                tokenService.issueFor(account),
                "Bearer",
                jwtProperties.expiry().toSeconds(),
                account.getRole(),
                doctorId,
                patientId);
    }
}