package com.aleem.ehealth.assistant;

import com.aleem.ehealth.knowledge.RetrievedChunk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Tests the parts of the assistant that don't need a model:
// how a raw model answer becomes the response we send back
class AssistantServiceTest {

    private final List<RetrievedChunk> chunks = List.of(
            new RetrievedChunk(1, "visiting-policy.md", "Cardiology ward", "...", 0.92),
            new RetrievedChunk(2, "visiting-policy.md", "ICU", "...", 0.71));

    @Test
    void anAnswerWithCitationsIsGroundedAndListsOnlyTheCitedSources() {
        AskResponse response = AssistantService.toResponse("Visits are 4 PM to 7 PM [1].", chunks);

        assertThat(response.grounded()).isTrue();
        assertThat(response.sources()).extracting(Citation::section).containsExactly("Cardiology ward");
    }

    @Test
    void aRefusalIsNeverGroundedEvenIfTheModelAddsACitation() {
        AskResponse response = AssistantService.toResponse(
                "I couldn't find this in the hospital's documents. [1]", chunks);

        assertThat(response.grounded()).isFalse();
        assertThat(response.sources()).isEmpty();
        assertThat(response.answer()).isEqualTo(AssistantService.NO_ANSWER);
    }

    @Test
    void medicalQuestionsGetTheReferralWithoutSources() {
        AskResponse response = AssistantService.toResponse(
                "I can't give medical advice. Please ask your doctor.", chunks);

        assertThat(response.answer()).isEqualTo(AssistantService.MEDICAL_REFERRAL);
        assertThat(response.grounded()).isFalse();
    }

    @Test
    void citationNumbersThatDontExistAreIgnored() {
        AskResponse response = AssistantService.toResponse("Some claim [7].", chunks);

        assertThat(response.grounded()).isFalse();
        assertThat(response.sources()).isEmpty();
    }

    @Test
    void anEmptyAnswerBecomesTheNoAnswerMessage() {
        AskResponse response = AssistantService.toResponse(null, chunks);

        assertThat(response.answer()).isEqualTo(AssistantService.NO_ANSWER);
    }
}