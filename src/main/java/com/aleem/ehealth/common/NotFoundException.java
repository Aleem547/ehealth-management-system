package com.aleem.ehealth.common;

// Thrown when someone asks for a record that doesn't exist, e.g. patient 999.
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}