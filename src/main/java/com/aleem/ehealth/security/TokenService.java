package com.aleem.ehealth.security;

import com.aleem.ehealth.account.UserAccount;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class TokenService {

    static final String ISSUER = "ehealth";

    private final JwtEncoder encoder;
    private final JwtProperties properties;

    public TokenService(JwtEncoder encoder, JwtProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public String issueFor(UserAccount account) {
        Instant now = Instant.now();

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plus(properties.expiry()))
                .subject(account.getId().toString())
                .claim("role", account.getRole().name());

        // Doctors and patients carry their profile id inside the token,
        // so "is this your own record?" checks need no extra database lookup.
        if (account.getDoctor() != null) {
            claims.claim("doctorId", account.getDoctor().getId());
        }
        if (account.getPatient() != null) {
            claims.claim("patientId", account.getPatient().getId());
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}