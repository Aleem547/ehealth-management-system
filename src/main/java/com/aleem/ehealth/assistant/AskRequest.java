package com.aleem.ehealth.assistant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Size limit: long inputs cost model time and are a common way to sneak in prompt attacks
public record AskRequest(@NotBlank @Size(max = 500) String question) {
}