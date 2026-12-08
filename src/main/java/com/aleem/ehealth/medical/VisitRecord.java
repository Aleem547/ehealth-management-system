package com.aleem.ehealth.medical;

import com.aleem.ehealth.appointment.Appointment;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// The doctor's record of one visit: notes, prescription and lab results.
// Write-once: there are no setters, and the service refuses a second record for a visit.
@Entity
@Table(name = "visit_records")
public class VisitRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", nullable = false, unique = true)
    private Appointment appointment;

    @Column(length = 500)
    private String diagnosis;

    @Column(nullable = false, length = 4000)
    private String notes;

    @Column(length = 500)
    private String followUp;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // BatchSize: loading many records' lines takes one query per list, not one per record
    @OneToMany(mappedBy = "visitRecord", cascade = CascadeType.PERSIST)
    @OrderBy("position")
    @BatchSize(size = 50)
    private List<PrescriptionItem> prescriptions = new ArrayList<>();

    @OneToMany(mappedBy = "visitRecord", cascade = CascadeType.PERSIST)
    @OrderBy("position")
    @BatchSize(size = 50)
    private List<LabResult> labResults = new ArrayList<>();

    protected VisitRecord() {
    }

    public VisitRecord(Appointment appointment, String diagnosis, String notes, String followUp) {
        this.appointment = appointment;
        this.diagnosis = diagnosis;
        this.notes = notes;
        this.followUp = followUp;
    }

    public void addPrescription(String medicine, String dose, String frequency, String duration, String instructions) {
        prescriptions.add(new PrescriptionItem(this, prescriptions.size() + 1, medicine, dose, frequency, duration, instructions));
    }

    public void addLabResult(LabResultData data) {
        labResults.add(new LabResult(this, labResults.size() + 1, data));
    }

    public Long getId() { return id; }
    public Appointment getAppointment() { return appointment; }
    public String getDiagnosis() { return diagnosis; }
    public String getNotes() { return notes; }
    public String getFollowUp() { return followUp; }
    public Instant getCreatedAt() { return createdAt; }
    public List<PrescriptionItem> getPrescriptions() { return prescriptions; }
    public List<LabResult> getLabResults() { return labResults; }
}
