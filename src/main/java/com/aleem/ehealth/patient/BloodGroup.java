package com.aleem.ehealth.patient;

import com.fasterxml.jackson.annotation.JsonValue;

public enum BloodGroup {
    A_POSITIVE("A+"), A_NEGATIVE("A-"),
    B_POSITIVE("B+"), B_NEGATIVE("B-"),
    AB_POSITIVE("AB+"), AB_NEGATIVE("AB-"),
    O_POSITIVE("O+"), O_NEGATIVE("O-");

    private final String label;

    BloodGroup(String label) {
        this.label = label;
    }

    // The API sends and accepts "A+" instead of "A_POSITIVE"
    @JsonValue
    public String label() {
        return label;
    }

    public static BloodGroup fromLabel(String label) {
        for (BloodGroup group : values()) {
            if (group.label.equals(label)) {
                return group;
            }
        }
        throw new IllegalArgumentException("Unknown blood group: " + label);
    }
}