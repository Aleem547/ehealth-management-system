package com.aleem.ehealth.knowledge;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

// Plain SQL instead of JPA: the vector column and similarity search
// are PostgreSQL features that JPA doesn't understand.
@Repository
public class KnowledgeBaseRepository {

    private final JdbcTemplate jdbc;

    public KnowledgeBaseRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // "<=>" is pgvector's cosine distance: 0 = same meaning, 2 = opposite.
    // Similarity = 1 - distance, so higher means closer.
    // ORDER BY the distance lets PostgreSQL use the HNSW index.
    public List<RetrievedChunk> findMostSimilar(float[] queryEmbedding, int limit) {
        String vector = toVectorText(queryEmbedding);
        return jdbc.query("""
                        SELECT id, source, section, content,
                               1 - (embedding <=> ?::vector) AS similarity
                        FROM kb_chunks
                        ORDER BY embedding <=> ?::vector
                        LIMIT ?
                        """,
                (row, rowNumber) -> new RetrievedChunk(
                        row.getLong("id"),
                        row.getString("source"),
                        row.getString("section"),
                        row.getString("content"),
                        row.getDouble("similarity")),
                vector, vector, limit);
    }

    public Optional<String> documentHash(String source) {
        return jdbc.queryForList(
                        "SELECT document_hash FROM kb_chunks WHERE source = ? LIMIT 1", String.class, source)
                .stream()
                .findFirst();
    }

    // Delete the old chunks and insert the new ones together:
    // a search never sees a half-updated document
    @Transactional
    public void replaceDocument(String source, String documentHash, List<Chunk> chunks, List<float[]> embeddings) {
        jdbc.update("DELETE FROM kb_chunks WHERE source = ?", source);

        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            Chunk chunk = chunks.get(i);
            rows.add(new Object[]{
                    source, chunk.section(), chunk.index(), chunk.content(),
                    documentHash, toVectorText(embeddings.get(i))});
        }
        // One round trip to the database for all chunks, instead of one per chunk
        jdbc.batchUpdate("""
                INSERT INTO kb_chunks (source, section, chunk_index, content, document_hash, embedding)
                VALUES (?, ?, ?, ?, ?, ?::vector)
                """, rows);
    }

    // Removes documents whose files were deleted
    public int removeSourcesNotIn(Set<String> currentSources) {
        int removed = 0;
        for (String source : jdbc.queryForList("SELECT DISTINCT source FROM kb_chunks", String.class)) {
            if (!currentSources.contains(source)) {
                removed += jdbc.update("DELETE FROM kb_chunks WHERE source = ?", source);
            }
        }
        return removed;
    }

    public long countChunks() {
        Long count = jdbc.queryForObject("SELECT count(*) FROM kb_chunks", Long.class);
        return count == null ? 0 : count;
    }

    // pgvector accepts vectors written as text: [0.1,0.2,0.3]
    static String toVectorText(float[] vector) {
        StringBuilder text = new StringBuilder(vector.length * 12).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(vector[i]);
        }
        return text.append(']').toString();
    }
}