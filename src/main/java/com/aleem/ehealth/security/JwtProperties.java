package com.aleem.ehealth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

// Spring fills this from the app.jwt section of application.yaml.
// "1h" becomes a Duration of one hour automatically.
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, Duration expiry) {
}