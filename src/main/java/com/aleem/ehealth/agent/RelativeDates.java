package com.aleem.ehealth.agent;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Small models are unreliable at calendar arithmetic, so Java works out
// "tomorrow" or "next Saturday" and hands the model the real date.
// Rule: a weekday means the first such day AFTER today, with or without "next".
// A weekday written together with an exact date ("Monday 7 December") is left alone:
// the patient already told us the date, and we must never replace it.
final class RelativeDates {

    private static final String MONTHS =
            "january|february|march|april|may|june|july|august|september|october|november|december";

    private static final Pattern WEEKDAY = Pattern.compile(
            "\\b(?:(?:next|this|coming)\\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b"
                    // not followed by a day number: "Monday 7 December", "Monday the 7th"
                    + "(?!,?\\s+(?:the\\s+)?\\d{1,2}(?:st|nd|rd|th)?\\b)"
                    // not followed by a month: "Monday, December 7"
                    + "(?!,?\\s+(?:" + MONTHS + ")\\b)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TODAY = Pattern.compile("\\btoday\\b", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("EEEE yyyy-MM-dd", Locale.ENGLISH);

    private RelativeDates() {
    }

    // Lines like: "next Saturday" = Saturday 2026-12-12. Empty if the message has none.
    static List<String> resolve(String message, LocalDate today) {
        return found(message, today).entrySet().stream()
                .map(entry -> "\"" + entry.getKey() + "\" = " + entry.getValue().format(DAY))
                .toList();
    }

    // Just the dates: the only days a proposal may use, when the patient named any
    static Set<LocalDate> datesIn(String message, LocalDate today) {
        return new LinkedHashSet<>(found(message, today).values());
    }

    private static Map<String, LocalDate> found(String message, LocalDate today) {
        String lower = message.toLowerCase(Locale.ROOT);
        Map<String, LocalDate> found = new LinkedHashMap<>();

        if (TODAY.matcher(message).find()) {
            found.put("today", today);
        }
        if (lower.contains("day after tomorrow")) {
            found.put("day after tomorrow", today.plusDays(2));
        } else if (lower.contains("tomorrow")) {
            found.put("tomorrow", today.plusDays(1));
        }

        Matcher weekday = WEEKDAY.matcher(message);
        while (weekday.find()) {
            DayOfWeek day = DayOfWeek.valueOf(weekday.group(1).toUpperCase(Locale.ROOT));
            found.putIfAbsent(weekday.group().trim(), today.with(TemporalAdjusters.next(day)));
        }
        return found;
    }
}