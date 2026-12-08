package com.aleem.ehealth.department;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.util.Arrays;
import java.util.List;

// Reference data, written only by the V5 migration: the app reads it, never changes it
@Entity
@Immutable
@Table(name = "departments")
public class Department {

    @Id
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false)
    private String description;

    // Stored as one comma-separated text, e.g. "skin, hair, nails"
    @Column(nullable = false)
    private String keywords;

    @Column(nullable = false)
    private int sortOrder;

    protected Department() {
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getSortOrder() { return sortOrder; }

    public List<String> keywordList() {
        return Arrays.stream(keywords.split(","))
                .map(String::trim)
                .filter(keyword -> !keyword.isEmpty())
                .toList();
    }
}
