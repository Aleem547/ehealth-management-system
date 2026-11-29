package com.aleem.ehealth.account;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Someone has to be able to add the first doctors.
// On startup, if no admin exists yet, we create one from the values in .env.
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminAccountInitializer(UserAccountRepository accounts,
                                   PasswordEncoder passwordEncoder,
                                   @Value("${app.admin.email}") String adminEmail,
                                   @Value("${app.admin.password}") String adminPassword) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (accounts.existsByRole(Role.ADMIN)) {
            return;
        }
        String email = adminEmail.trim().toLowerCase();
        accounts.save(UserAccount.admin(email, passwordEncoder.encode(adminPassword)));
        log.info("Created the first admin account: {}", email);
    }
}