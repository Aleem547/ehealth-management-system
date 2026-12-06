package com.aleem.ehealth.agent;

import java.util.List;

// reply:    what the agent says to the patient
// proposal: a booking waiting for the patient's Confirm, or null
// steps:    every tool the agent called, in order (for the screen, debugging and evals)
public record AgentResponse(String reply, BookingProposal proposal, List<String> steps) {
}