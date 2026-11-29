package com.aleem.ehealth.account;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfig {

    // Hashes with BCrypt and stores the algorithm's name in front of the hash,
    // like "{bcrypt}$2a$10$...". If we ever move to a stronger algorithm,
    // old passwords keep working and get upgraded as people log in.
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}