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

// One line of a prescription: "Paracetamol, 500 mg, twice a day, 5 days"
@Entity
@Table(name = "prescription_items")
public class PrescriptionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "visit_record_id", nullable = false)
    private VisitRecord visitRecord;

    // Keeps the lines in the order the doctor wrote them
    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 200)
    private String medicine;

    @Column(nullable = false, length = 100)
    private String dose;

    @Column(nullable = false, length = 100)
    private String frequency;

    @Column(nullable = false, length = 100)
    private String duration;

    @Column(length = 500)
    private String instructions;

    protected PrescriptionItem() {
    }

    PrescriptionItem(VisitRecord visitRecord, int position, String medicine, String dose,
                     String frequency, String duration, String instructions) {
        this.visitRecord = visitRecord;
        this.position = position;
        this.medicine = medicine;
        this.dose = dose;
        this.frequency = frequency;
        this.duration = duration;
        this.instructions = instructions;
    }

    public String getMedicine() { return medicine; }
    public String getDose() { return dose; }
    public String getFrequency() { return frequency; }
    public String getDuration() { return duration; }
    public String getInstructions() { return instructions; }
}
