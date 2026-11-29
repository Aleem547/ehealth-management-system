package com.aleem.ehealth.doctor;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public DoctorResponse register(@Valid @RequestBody DoctorRequest request) {
        return DoctorResponse.from(doctorService.register(request));
    }

    // Any logged-in user can look up doctors: patients need this to book
    @GetMapping("/{id}")
    public DoctorResponse get(@PathVariable Long id) {
        return DoctorResponse.from(doctorService.get(id));
    }

    @GetMapping
    public PageResponse<DoctorResponse> list(
            @RequestParam(required = false) String specialization,
            @PageableDefault(size = 20, sort = "lastName") Pageable pageable) {
        return PageResponse.from(doctorService.list(specialization, pageable), DoctorResponse::from);
    }
}