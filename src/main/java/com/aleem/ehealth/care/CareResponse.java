package com.aleem.ehealth.care;

import com.aleem.ehealth.agent.BookingProposal;
import com.aleem.ehealth.assistant.Citation;

import java.util.List;

// One shape for both assistants, so the page draws every answer the same way.
// route:     which assistant answered
// reply:     the text for the patient
// sources:   the documents a QUESTION answer came from (empty for BOOKING)
// grounded:  true when a QUESTION answer cites at least one real source
// proposal:  a booking waiting for Confirm (BOOKING only), or null
// steps:     how the message was routed, then every tool the agent called
public record CareResponse(
        Route route,
        String reply,
        List<Citation> sources,
        boolean grounded,
        BookingProposal proposal,
        List<String> steps) {
}
