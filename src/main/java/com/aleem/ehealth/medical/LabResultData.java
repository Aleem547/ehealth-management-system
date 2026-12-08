package com.aleem.ehealth.medical;

import java.time.LocalDate;

// The plain values of one lab result, passed from the request into the entity
public record LabResultData(String testName, String result, String unit, String referenceRange, LocalDate takenOn) {
}
