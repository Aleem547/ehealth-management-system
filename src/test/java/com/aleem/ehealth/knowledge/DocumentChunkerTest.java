package com.aleem.ehealth.knowledge;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentChunkerTest {

    private static final String DOCUMENT = """
            # Visiting Policy

            Intro line.

            ## Cardiology ward

            Visiting hours are 4:00 PM to 7:00 PM.

            ## ICU

            Only immediate family.
            """;

    @Test
    void makesOneChunkPerSection() {
        List<Chunk> chunks = DocumentChunker.chunk("visiting-policy.md", DOCUMENT);

        assertThat(chunks).extracting(Chunk::section)
                .containsExactly("Introduction", "Cardiology ward", "ICU");
    }

    @Test
    void eachChunkSaysWhichDocumentAndSectionItCameFrom() {
        Chunk cardiology = DocumentChunker.chunk("visiting-policy.md", DOCUMENT).get(1);

        assertThat(cardiology.content()).startsWith("Visiting Policy > Cardiology ward");
        assertThat(cardiology.content()).contains("4:00 PM to 7:00 PM");
        assertThat(cardiology.source()).isEqualTo("visiting-policy.md");
    }

    @Test
    void splitsALongSectionIntoSeveralChunks() {
        String longParagraph = "word ".repeat(200);   // about 1000 characters
        String document = "# Title\n\n## Long\n\n" + longParagraph + "\n\n" + longParagraph;

        List<Chunk> chunks = DocumentChunker.chunk("long.md", document);

        assertThat(chunks).hasSize(2);
        assertThat(chunks).allSatisfy(chunk ->
                assertThat(chunk.content().length()).isLessThan(DocumentChunker.MAX_CHARS + 100));
    }
}