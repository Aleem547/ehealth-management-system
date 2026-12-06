package com.aleem.ehealth.appointment;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.DayOfWeek;
import java.time.ZoneId;

// Filled from the app.clinic section of application.yaml
@ConfigurationProperties(prefix = "app.clinic")
public record ClinicHours(
        ZoneId zone,
        int opensAtHour,
        int closesAtHour,
        int slotMinutes,
        DayOfWeek closedDay,
        int maxDaysAhead) {
}