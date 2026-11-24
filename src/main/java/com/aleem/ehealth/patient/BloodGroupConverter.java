package com.aleem.ehealth.patient;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

// autoApply: every BloodGroup field in any entity uses this converter automatically
@Converter(autoApply = true)
public class BloodGroupConverter implements AttributeConverter<BloodGroup, String> {

    @Override
    public String convertToDatabaseColumn(BloodGroup group) {
        return group == null ? null : group.label();
    }

    @Override
    public BloodGroup convertToEntityAttribute(String label) {
        return label == null ? null : BloodGroup.fromLabel(label);
    }
}