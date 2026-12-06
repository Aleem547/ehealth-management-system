package com.aleem.ehealth.assistant;

// A source the answer actually used: [number] -> which document and section
public record Citation(int number, String source, String section, double similarity) {
}