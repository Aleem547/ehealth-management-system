package com.aleem.ehealth.agent;

import java.time.DayOfWeek;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.Month;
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
public final class RelativeDates {

    private static final String MONTHS =
            "january|february|march|april|may|june|july|august|september|october|november|december";

    private static final Pattern WEEKDAY = Pattern.compile(
            "\\b(?:(?:next|this|coming)\\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b"
                    // not followed by a day number: "Monday 7 December", "Monday the 7th"
                    + "(?!,?\\s+(?:the\\s+)?\\d{1,2}(?:st|nd|rd|th)?\\b)"
                    // not followed by a month: "Monday, December 7"
                    + "(?!,?\\s+(?:" + MONTHS + ")\\b)",
            Pattern.CASE_INSENSITIVE);
    // Exact dates: "13 December", "13th of December", "December 13", "2026-12-13"
    private static final Pattern DAY_MONTH = Pattern.compile(
            "\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?(" + MONTHS + ")\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MONTH_DAY = Pattern.compile(
            "\\b(" + MONTHS + ")\\s+(\\d{1,2})(?:st|nd|rd|th)?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ISO_DATE = Pattern.compile("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b");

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

    // Every day the patient named, in words or as an exact date.
    // When there are any, a proposal may only use one of them.
    public static Set<LocalDate> datesIn(String message, LocalDate today) {
        Set<LocalDate> dates = new LinkedHashSet<>(found(message, today).values());

        Matcher dayMonth = DAY_MONTH.matcher(message);
        while (dayMonth.find()) {
            exactDate(Integer.parseInt(dayMonth.group(1)), dayMonth.group(2), today).ifPresent(dates::add);
        }
        Matcher monthDay = MONTH_DAY.matcher(message);
        while (monthDay.find()) {
            exactDate(Integer.parseInt(monthDay.group(2)), monthDay.group(1), today).ifPresent(dates::add);
        }
        Matcher iso = ISO_DATE.matcher(message);
        while (iso.find()) {
            try {
                dates.add(LocalDate.parse(iso.group()));
            } catch (DateTimeException ignored) {
                // "2026-13-45" is not a date: nothing to add
            }
        }
        return dates;
    }

    // "13 December" means the next 13 December from today: this year, or next year if it has passed
    private static java.util.Optional<LocalDate> exactDate(int day, String monthName, LocalDate today) {
        try {
            Month month = Month.valueOf(monthName.toUpperCase(Locale.ROOT));
            LocalDate date = LocalDate.of(today.getYear(), month, day);
            return java.util.Optional.of(date.isBefore(today) ? date.plusYears(1) : date);
        } catch (DateTimeException e) {
            return java.util.Optional.empty();
        }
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