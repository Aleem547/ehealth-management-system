package com.aleem.ehealth.knowledge;

// A chunk found by a search, with how similar it is to the question (0 to 1)
public record RetrievedChunk(long id, String source, String section, String content, double similarity) {
}