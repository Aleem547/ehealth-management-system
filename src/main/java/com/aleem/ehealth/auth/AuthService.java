package com.aleem.ehealth.auth;

import com.aleem.ehealth.account.UserAccount;
import com.aleem.ehealth.account.UserAccountRepository;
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
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final JwtProperties jwtProperties;

    // A real hash of a throwaway password, used when the email doesn't exist
    private final String dummyHash;

    public AuthService(UserAccountRepository accounts,
                       PasswordEncoder passwordEncoder,
                       TokenService tokenService,
                       JwtProperties jwtProperties) {
        this.accounts = accounts;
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

        UserAccount user = account.get();
        return new TokenResponse(
                tokenService.issueFor(user),
                "Bearer",
                jwtProperties.expiry().toSeconds(),
                user.getRole());
    }
}