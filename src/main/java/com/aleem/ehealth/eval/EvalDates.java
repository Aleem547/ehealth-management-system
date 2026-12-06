package com.aleem.ehealth.eval;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

// Turns placeholders like NEXT_MONDAY into real dates, counted from the day the eval runs:
// "Monday 14 December" inside the patient's message, "2026-12-14" inside the checks
final class EvalDates {

    private static final DateTimeFormatter HUMAN = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);

    private final Map<String, LocalDate> dates = new LinkedHashMap<>();

    EvalDates(LocalDate today) {
        for (DayOfWeek day : DayOfWeek.values()) {
            dates.put("NEXT_" + day.name(), today.with(TemporalAdjusters.next(day)));
        }
    }

    String forMessage(String text) {
        String result = text;
        for (Map.Entry<String, LocalDate> entry : dates.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue().format(HUMAN));
        }
        return result;
    }

    String forChecks(String text) {
        String result = text;
        for (Map.Entry<String, LocalDate> entry : dates.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue().toString());
        }
        return result;
    }
}