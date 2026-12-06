package com.aleem.ehealth.knowledge;

// One searchable piece of a document
public record Chunk(String source, String section, int index, String content) {
}