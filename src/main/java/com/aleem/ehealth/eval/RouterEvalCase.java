package com.aleem.ehealth.eval;

import com.aleem.ehealth.care.Route;

// One message for the AI booking chat's router, and where it should go.
// lastRoute and rescheduling describe the conversation it arrives in.
public record RouterEvalCase(String id, String message, Route lastRoute, Boolean rescheduling, Route expected) {

    // Most cases leave "rescheduling" out: that means false
    public boolean isRescheduling() {
        return Boolean.TRUE.equals(rescheduling);
    }
}
