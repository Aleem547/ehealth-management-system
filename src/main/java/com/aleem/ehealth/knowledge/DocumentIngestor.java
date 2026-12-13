package com.aleem.ehealth.knowledge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

// On startup: read every document, split it into chunks, embed them, store them.
// Unchanged documents are skipped, so restarts don't re-embed everything.
// Switched off in tests, which have no AI model to talk to.
@Component
@ConditionalOnProperty(name = "app.knowledge.ingest-on-startup", havingValue = "true", matchIfMissing = true)
public class DocumentIngestor implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestor.class);

    private final EmbeddingModel embeddingModel;
    private final KnowledgeBaseRepository knowledgeBase;
    // A label put in front of every chunk, for embedding models trained with one
    // (see app.knowledge.document-prefix). Empty for models that don't use it.
    private final String documentPrefix;

    public DocumentIngestor(EmbeddingModel embeddingModel, KnowledgeBaseRepository knowledgeBase,
                            @Value("${app.knowledge.document-prefix:}") String documentPrefix) {
        this.embeddingModel = embeddingModel;
        this.knowledgeBase = knowledgeBase;
        this.documentPrefix = documentPrefix;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            ingestAll();
        } catch (RuntimeException e) {
            // The rest of the hospital system must keep working even if the AI model is down
            log.warn("Knowledge base was not updated: {}", e.getMessage());
        }
    }

    void ingestAll() {
        Resource[] files = findDocuments();
        Set<String> sources = new HashSet<>();
        int embedded = 0;
        int unchanged = 0;

        for (Resource file : files) {
            String source = file.getFilename();
            String markdown = read(file);
            String hash = sha256(markdown);
            sources.add(source);

            if (knowledgeBase.documentHash(source).filter(hash::equals).isPresent()) {
                unchanged++;
                continue;
            }

            List<Chunk> chunks = DocumentChunker.chunk(source, markdown);
            // One call embeds every chunk of the document, instead of one call per chunk
            List<float[]> embeddings = embeddingModel.embed(
                    chunks.stream().map(chunk -> documentPrefix + chunk.content()).toList());
            knowledgeBase.replaceDocument(source, hash, chunks, embeddings);

            log.info("Embedded {} ({} chunks)", source, chunks.size());
            embedded++;
        }

        int removed = knowledgeBase.removeSourcesNotIn(sources);
        log.info("Knowledge base ready: {} documents embedded, {} unchanged, {} old chunks removed, {} chunks in total",
                embedded, unchanged, removed, knowledgeBase.countChunks());
    }

    private static Resource[] findDocuments() {
        try {
            return new PathMatchingResourcePatternResolver().getResources("classpath:documents/*.md");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Resource file) {
        try {
            return file.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in Java", e);
        }
    }
}