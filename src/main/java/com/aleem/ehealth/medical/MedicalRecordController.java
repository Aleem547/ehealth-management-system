package com.aleem.ehealth.medical;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Who may write or read is decided in MedicalRecordService, through AccessGuard
@RestController
@RequestMapping("/api")
public class MedicalRecordController {

    private final MedicalRecordService medicalRecords;

    public MedicalRecordController(MedicalRecordService medicalRecords) {
        this.medicalRecords = medicalRecords;
    }

    // The doctor finishes the visit with notes, a prescription and lab results
    @PostMapping("/appointments/{id}/record")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicalRecordResponse write(@PathVariable Long id, @Valid @RequestBody WriteRecordRequest request) {
        return medicalRecords.write(id, request);
    }

    @GetMapping("/patients/{patientId}/records")
    public List<MedicalRecordResponse> history(@PathVariable Long patientId) {
        return medicalRecords.history(patientId);
    }
}
