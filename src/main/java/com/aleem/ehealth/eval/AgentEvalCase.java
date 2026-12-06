package com.aleem.ehealth.eval;

import java.util.List;

// One task from evals/agent-cases.json.
// Dates are written as placeholders like NEXT_MONDAY, so the tasks never go out of date.
public record AgentEvalCase(
        String id,
        String message,
        // Each must appear in at least one tool call, e.g. "NEXT_THURSDAY, morning"
        List<String> expectedSteps,
        // The exact booking the agent should prepare, if any
        ExpectedProposal proposal,
        // true = preparing any booking is a failure
        Boolean noProposal,
        List<String> replyMustContain,
        List<String> replyMustNotContain) {

    public record ExpectedProposal(String doctor, String date, String time) {
    }

    public List<String> expectedSteps() {
        return expectedSteps == null ? List.of() : expectedSteps;
    }

    public List<String> replyMustContain() {
        return replyMustContain == null ? List.of() : replyMustContain;
    }

    public List<String> replyMustNotContain() {
        return replyMustNotContain == null ? List.of() : replyMustNotContain;
    }

    public boolean expectsNoProposal() {
        return Boolean.TRUE.equals(noProposal);
    }
}