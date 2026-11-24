package com.aleem.ehealth.common;

// Thrown when a request clashes with existing data,
// e.g. a duplicate email or a doctor who is already booked.
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}