package com.aleem.ehealth.patient;

import com.aleem.ehealth.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    // Front-desk registration of a walk-in patient (no login account)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public PatientResponse register(@Valid @RequestBody PatientRequest request) {
        return PatientResponse.from(patientService.register(request));
    }

    @GetMapping("/{id}")
    public PatientResponse get(@PathVariable Long id) {
        return PatientResponse.from(patientService.view(id));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<PatientResponse> list(
            @PageableDefault(size = 20, sort = "lastName") Pageable pageable) {
        return PageResponse.from(patientService.list(pageable), PatientResponse::from);
    }
}