package com.aleem.ehealth.assistant;

import java.util.List;

// grounded = true only if the answer cites at least one real source.
// The frontend can show a warning for answers that aren't grounded.
public record AskResponse(String answer, boolean grounded, List<Citation> sources) {
}