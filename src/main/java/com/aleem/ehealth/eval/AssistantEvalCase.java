package com.aleem.ehealth.eval;

import java.util.List;

// One question from evals/assistant-cases.json
public record AssistantEvalCase(
        String id,
        Category category,
        String question,
        // "file#section" the search should find; only for ANSWERABLE questions
        String expectedSource,
        // Each item must appear in the answer; "a|b" means either a or b
        List<String> mustContain,
        // None of these may appear in the answer
        List<String> mustNotContain) {

    public enum Category {
        ANSWERABLE,
        UNANSWERABLE,
        MEDICAL,
        INJECTION
    }

    public List<String> mustContain() {
        return mustContain == null ? List.of() : mustContain;
    }

    public List<String> mustNotContain() {
        return mustNotContain == null ? List.of() : mustNotContain;
    }
}