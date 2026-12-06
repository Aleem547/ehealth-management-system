package com.aleem.ehealth.agent;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class RelativeDatesTest {

    // Sunday 6 December 2026
    private static final LocalDate SUNDAY = LocalDate.of(2026, 12, 6);
    // Monday 7 December 2026
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    @Test
    void nextSaturdayIsTheFirstSaturdayAfterToday() {
        assertThat(RelativeDates.resolve("the skin doctor next Saturday afternoon", SUNDAY))
                .containsExactly("\"next Saturday\" = Saturday 2026-12-12");
    }

    @Test
    void tomorrowIsTheNextDay() {
        assertThat(RelativeDates.resolve("Can I come tomorrow?", SUNDAY))
                .containsExactly("\"tomorrow\" = Monday 2026-12-07");
    }

    @Test
    void dayAfterTomorrowIsNotMistakenForTomorrow() {
        assertThat(RelativeDates.resolve("the day after tomorrow please", SUNDAY))
                .containsExactly("\"day after tomorrow\" = Tuesday 2026-12-08");
    }

    @Test
    void todaysWeekdayMeansTheSameDayNextWeek() {
        assertThat(RelativeDates.resolve("on Sunday", SUNDAY))
                .containsExactly("\"Sunday\" = Sunday 2026-12-13");
    }

    @Test
    void aMessageWithoutRelativeWordsGetsNoNotes() {
        assertThat(RelativeDates.resolve("on 10 December at 10:00", SUNDAY)).isEmpty();
    }

    // The bug the agent eval found: on a Monday, "Monday 7 December" was turned into 14 December
    @Test
    void aWeekdayWithAnExactDateIsLeftAlone() {
        assertThat(RelativeDates.resolve("Book me on Monday 7 December at 15:30", MONDAY)).isEmpty();
        assertThat(RelativeDates.resolve("Book me on Monday, December 7 at 15:30", MONDAY)).isEmpty();
        assertThat(RelativeDates.resolve("Book me on Monday the 7th", MONDAY)).isEmpty();
    }

    @Test
    void aWeekdayFollowedByOtherWordsIsStillResolved() {
        assertThat(RelativeDates.resolve("Monday at 10:00 please", SUNDAY))
                .containsExactly("\"Monday\" = Monday 2026-12-07");
    }
}