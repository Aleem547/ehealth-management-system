package com.aleem.ehealth.care;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

// The router's rules, without a model. Unclear messages return empty here:
// in the app, those are the only ones that ask the model.
class CareRouterTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    private static Optional<Route> rules(String message) {
        return rules(message, null, false);
    }

    private static Optional<Route> rules(String message, Route lastRoute, boolean rescheduling) {
        return CareRouter.byRules(message, lastRoute, rescheduling, TODAY).map(CareRouter.Decision::route);
    }

    @Test
    void clearBookingRequestsGoToTheAgentWithoutTheModel() {
        assertThat(rules("Book me with a dermatologist next Monday at 10")).contains(Route.BOOKING);
        assertThat(rules("Is Dr. Rao available on Friday?")).contains(Route.BOOKING);
        assertThat(rules("What are my appointments?")).contains(Route.BOOKING);
        assertThat(rules("Please reschedule my visit")).contains(Route.BOOKING);
        // Asked as a question, but it is a real request
        assertThat(rules("Can I book Dr. Rao on Monday at 10?")).contains(Route.BOOKING);
    }

    @Test
    void howToQuestionsGoToTheAssistantEvenWithBookingWords() {
        assertThat(rules("How do I book an appointment?")).contains(Route.QUESTION);
        assertThat(rules("How can I cancel my appointment?")).contains(Route.QUESTION);
        assertThat(rules("Where can I see my prescriptions?")).contains(Route.QUESTION);
        // Router eval R21: the model sent this to booking because it mentions an appointment
        assertThat(rules("How early should I arrive for my appointment?")).contains(Route.QUESTION);
    }

    @Test
    void aShortReplyInABookingChatStaysWithTheAgent() {
        assertThat(rules("Thursday at 11", Route.BOOKING, false)).contains(Route.BOOKING);
        assertThat(rules("yes please", Route.BOOKING, false)).contains(Route.BOOKING);
        // The same words in a new conversation are not decided by rules
        assertThat(rules("yes please")).isEmpty();
    }

    // Found by hand: right after a booking, this went to the booking agent
    @Test
    void aNewQuestionInABookingChatGoesToTheAssistant() {
        assertThat(rules("How do I cancel an appointment?", Route.BOOKING, false)).contains(Route.QUESTION);
        // Short, but a new question: left to the model, not glued to the booking
        assertThat(rules("Is parking free?", Route.BOOKING, false)).isEmpty();
    }

    @Test
    void movingAVisitAlwaysGoesToTheAgent() {
        assertThat(rules("Move my appointment to another time", null, true)).contains(Route.BOOKING);
    }

    @Test
    void unclearMessagesAreLeftToTheModel() {
        assertThat(rules("When can I visit my father on the cardiology ward?")).isEmpty();
        assertThat(rules("I need to see a skin doctor")).isEmpty();
    }

    @Test
    void anythingButAClearBookingAnswerCountsAsAQuestion() {
        assertThat(CareRouter.parse("BOOKING")).isEqualTo(Route.BOOKING);
        assertThat(CareRouter.parse(" booking.\n")).isEqualTo(Route.BOOKING);
        assertThat(CareRouter.parse("QUESTION")).isEqualTo(Route.QUESTION);
        assertThat(CareRouter.parse("I think this is about booking")).isEqualTo(Route.QUESTION);
        assertThat(CareRouter.parse(null)).isEqualTo(Route.QUESTION);
    }
}
