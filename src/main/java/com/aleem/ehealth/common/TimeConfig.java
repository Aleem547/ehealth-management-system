package com.aleem.ehealth.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// Code that asks "what time is it?" gets the time from this Clock instead of
// calling Instant.now() directly. Tests can then pass a fixed clock and get
// the same result every time they run.
@Configuration
public class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}