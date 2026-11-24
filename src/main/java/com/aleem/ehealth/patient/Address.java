package com.aleem.ehealth.patient;

import jakarta.persistence.Embeddable;

// Embeddable: no table of its own, its fields live inside the patients table.
// A record is a compact, read-only class: to change an address, you replace it.
@Embeddable
public record Address(String addressLine, String city, String state, String postalCode) {
}