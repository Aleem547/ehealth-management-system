package com.aleem.ehealth.medical;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

// A lab result the doctor types in: "Haemoglobin, 13.2 g/dL, normal 12-15.5"
@Entity
@Table(name = "lab_results")
public class LabResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_record_id", nullable = false)
    private VisitRecord visitRecord;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 200)
    private String testName;

    @Column(nullable = false, length = 200)
    private String result;

    @Column(length = 50)
    private String unit;

    @Column(length = 100)
    private String referenceRange;

    @Column(nullable = false)
    private LocalDate takenOn;

    protected LabResult() {
    }

    LabResult(VisitRecord visitRecord, int position, LabResultData data) {
        this.visitRecord = visitRecord;
        this.position = position;
        this.testName = data.testName();
        this.result = data.result();
        this.unit = data.unit();
        this.referenceRange = data.referenceRange();
        this.takenOn = data.takenOn();
    }

    public String getTestName() { return testName; }
    public String getResult() { return result; }
    public String getUnit() { return unit; }
    public String getReferenceRange() { return referenceRange; }
    public LocalDate getTakenOn() { return takenOn; }
}
