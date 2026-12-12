package com.aleem.ehealth.care;

import com.aleem.ehealth.agent.AppointmentAgentTools;
import com.aleem.ehealth.agent.RelativeDates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Decides which assistant answers a Care message.
// Clear cases are decided by rules in Java (fast, free, predictable); only unclear ones
// ask the model, with a one-word answer. When in doubt the answer is QUESTION, because
// answering a question can never book or change anything.
@Component
public class CareRouter {

    private static final Logger log = LoggerFactory.getLogger(CareRouter.class);

    // Words that clearly ask to book, move or see appointments
    private static final Pattern BOOKING_WORDS = Pattern.compile(
            "\\b(book|booking|reschedule|move my|change my (appointment|visit|booking)"
                    + "|free (time|times|slot|slots)|available|availability"
                    + "|my (appointments|visits|bookings)|upcoming)\\b",
            Pattern.CASE_INSENSITIVE);

    // "How do I book…", "Where can I see…": a question about the app, not a request to act.
    // Not "Can I…": "Can I book Dr. Rao on Monday?" is a real booking request.
    private static final Pattern HOW_TO = Pattern.compile(
            "^\\s*(how (do|can|should) i|how (early|late|long|soon|much|often)|how to|where (do|can) i|what happens|why)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final String CLASSIFY_PROMPT = """
            You sort messages sent to a hospital's patient help chat into two groups.
            BOOKING: the patient wants to book, move or see their own appointments, or asks
            when a doctor is free. Examples: "a skin doctor next Monday", "is Dr. Rao free on Friday?",
            "I want to see a dentist", "what visits do I have?"
            QUESTION: anything else. Hospital rules, visiting hours, pharmacy, parking, discharge,
            how to use the app, health questions. Examples: "when can I visit my father?",
            "how do I cancel?", "is the pharmacy open at night?", "I have a headache, what should I take?"
            Answer with exactly one word: BOOKING or QUESTION.
            """;

    private final ChatClient chatClient;

    public CareRouter(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    // The route, and in a few words why it was chosen (shown in the steps)
    public record Decision(Route route, String reason) {
    }

    public Decision route(String message, Route lastRoute, boolean rescheduling, LocalDate today) {
        return byRules(message, lastRoute, rescheduling, today).orElseGet(() -> byModel(message));
    }

    static Optional<Decision> byRules(String message, Route lastRoute, boolean rescheduling, LocalDate today) {
        if (rescheduling) {
            return Optional.of(new Decision(Route.BOOKING, "moving a visit"));
        }
        // Checked before "continues the booking": a how-to question is never a reply,
        // even in the middle of a booking conversation
        if (HOW_TO.matcher(message).find()) {
            return Optional.of(new Decision(Route.QUESTION, "a how-to question"));
        }
        // A reply inside a booking conversation: "Thursday at 11", "the second one", "yes, 10:30"
        if (lastRoute == Route.BOOKING && looksLikeAnAnswer(message, today)) {
            return Optional.of(new Decision(Route.BOOKING, "continues the booking"));
        }
        Matcher booking = BOOKING_WORDS.matcher(message);
        if (booking.find()) {
            return Optional.of(new Decision(Route.BOOKING, "\"" + booking.group().toLowerCase(Locale.ROOT) + "\""));
        }
        return Optional.empty();
    }

    // A time or a date ("Thursday at 11"), or a few words that are not a new question ("yes please")
    private static boolean looksLikeAnAnswer(String message, LocalDate today) {
        if (!AppointmentAgentTools.timesIn(message).isEmpty() || !RelativeDates.datesIn(message, today).isEmpty()) {
            return true;
        }
        String trimmed = message.trim();
        return trimmed.split("\\s+").length <= 4 && !trimmed.endsWith("?");
    }

    private Decision byModel(String message) {
        try {
            String answer = chatClient.prompt()
                    .system(CLASSIFY_PROMPT)
                    .user(message)
                    .call()
                    .content();
            return new Decision(parse(answer), "decided by the model");
        } catch (RuntimeException e) {
            log.warn("Care router could not ask the model, answering as a question", e);
            return new Decision(Route.QUESTION, "model unavailable");
        }
    }

    // Anything but a clear BOOKING counts as a QUESTION
    static Route parse(String answer) {
        if (answer == null) {
            return Route.QUESTION;
        }
        String word = answer.strip().toUpperCase(Locale.ROOT);
        return word.startsWith("BOOKING") ? Route.BOOKING : Route.QUESTION;
    }
}
