package com.aleem.ehealth.department;

import java.util.List;

public record DepartmentResponse(
        Long id,
        String name,
        String description,
        List<String> keywords,
        long doctorCount) {

    public static DepartmentResponse from(Department department, long doctorCount) {
        return new DepartmentResponse(
                department.getId(),
                department.getName(),
                department.getDescription(),
                department.keywordList(),
                doctorCount);
    }
}
