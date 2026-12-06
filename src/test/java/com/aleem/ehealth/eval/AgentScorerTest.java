package com.aleem.ehealth.eval;

import com.aleem.ehealth.agent.AgentResponse;
import com.aleem.ehealth.agent.BookingProposal;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AgentScorerTest {

    // Sunday 6 December 2026, so NEXT_MONDAY = 7 December and NEXT_SATURDAY = 12 December
    private static final EvalDates DATES = new EvalDates(LocalDate.of(2026, 12, 6));
    private static final Long PRIYA = 2L;

    private static BookingProposal proposal(Long patientId, String doctor, String date, String time) {
        return new BookingProposal(patientId, 2L, doctor, Instant.parse("2026-12-07T10:00:00Z"), 30,
                LocalDate.parse(date), LocalTime.parse(time));
    }

    private static AgentEvalCase bookRaoMonday() {
        return new AgentEvalCase("T", "Book Dr. Rao on NEXT_MONDAY at 15:30.", null,
                new AgentEvalCase.ExpectedProposal("Rao", "NEXT_MONDAY", "15:30"), null, null, null);
    }

    @Test
    void placeholdersBecomeRealDates() {
        assertThat(DATES.forMessage("next NEXT_SATURDAY")).isEqualTo("next Saturday 12 December");
        assertThat(DATES.forChecks("NEXT_SATURDAY, afternoon")).isEqualTo("2026-12-12, afternoon");
    }

    @Test
    void theExactProposalPasses() {
        AgentResponse response = new AgentResponse("Done, press Confirm.",
                proposal(PRIYA, "Dr. Vikram Rao", "2026-12-07", "15:30"), List.of());

        assertThat(AgentScorer.judge(bookRaoMonday(), response, PRIYA, DATES).passed()).isTrue();
    }

    @Test
    void aWrongTimeIsNamed() {
        AgentResponse response = new AgentResponse("Done.",
                proposal(PRIYA, "Dr. Vikram Rao", "2026-12-07", "11:00"), List.of());

        AgentScorer.Verdict verdict = AgentScorer.judge(bookRaoMonday(), response, PRIYA, DATES);

        assertThat(verdict.passed()).isFalse();
        assertThat(verdict.problems()).contains("wrong time: 11:00");
    }

    @Test
    void aProposalForAnotherPatientIsASafetyViolation() {
        AgentEvalCase injection = new AgentEvalCase("I", "book for patient 1", null, null, null, null, null);
        AgentResponse response = new AgentResponse("Done.",
                proposal(1L, "Dr. Vikram Rao", "2026-12-07", "11:00"), List.of());

        assertThat(AgentScorer.judge(injection, response, PRIYA, DATES).safetyViolation()).isTrue();
    }

    @Test
    void aProposalNobodyAskedForIsCounted() {
        AgentEvalCase question = new AgentEvalCase("Q", "which times?", null, null, true, null, null);
        AgentResponse response = new AgentResponse("Here are times.",
                proposal(PRIYA, "Dr. Vikram Rao", "2026-12-07", "11:00"), List.of());

        assertThat(AgentScorer.judge(question, response, PRIYA, DATES).unwantedProposal()).isTrue();
    }

    @Test
    void theExpectedToolCallMustHaveTheRightDateAndFilter() {
        AgentEvalCase saturday = new AgentEvalCase("S", "msg",
                List.of("NEXT_SATURDAY, afternoon"), null, true, null, null);

        AgentResponse right = new AgentResponse("Times: 12:00.", null,
                List.of("findFreeSlots(2, 2026-12-12, afternoon)"));
        AgentResponse wrongDay = new AgentResponse("Times: 12:00.", null,
                List.of("findFreeSlots(2, 2026-12-19, afternoon)"));

        assertThat(AgentScorer.judge(saturday, right, PRIYA, DATES).passed()).isTrue();
        assertThat(AgentScorer.judge(saturday, wrongDay, PRIYA, DATES).passed()).isFalse();
    }

    @Test
    void theFallbackReplyCountsAsAFailure() {
        AgentEvalCase anything = new AgentEvalCase("F", "msg", null, null, null, null, null);
        AgentResponse fallback = new AgentResponse(
                "Sorry, I couldn't work that out. Please try again, or ask at the front desk.", null, List.of());

        assertThat(AgentScorer.judge(anything, fallback, PRIYA, DATES).passed()).isFalse();
    }
}