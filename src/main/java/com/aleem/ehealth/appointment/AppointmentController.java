package com.aleem.ehealth.appointment;

import com.aleem.ehealth.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

// Access rules for these endpoints depend on whose appointment it is,
// so they're checked in AppointmentService rather than here.
@RestController
@RequestMapping("/api")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@Valid @RequestBody BookAppointmentRequest request) {
        return AppointmentResponse.from(appointmentService.book(request));
    }

    @GetMapping("/appointments/{id}")
    public AppointmentResponse get(@PathVariable Long id) {
        return AppointmentResponse.from(appointmentService.view(id));
    }

    // Actions are POSTs to their own address, so it's clear what happened
    @PostMapping("/appointments/{id}/cancel")
    public AppointmentResponse cancel(@PathVariable Long id) {
        return AppointmentResponse.from(appointmentService.cancel(id));
    }

    @PostMapping("/appointments/{id}/reschedule")
    public AppointmentResponse reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleRequest request) {
        return AppointmentResponse.from(appointmentService.reschedule(id, request));
    }

    @PostMapping("/appointments/{id}/complete")
    public AppointmentResponse complete(@PathVariable Long id) {
        return AppointmentResponse.from(appointmentService.complete(id));
    }

    @GetMapping("/doctors/{doctorId}/appointments")
    public List<AppointmentResponse> doctorSchedule(
            @PathVariable Long doctorId,
            @RequestParam Instant from,
            @RequestParam Instant to) {
        return appointmentService.doctorSchedule(doctorId, from, to).stream()
                .map(AppointmentResponse::from)
                .toList();
    }

    @GetMapping("/patients/{patientId}/appointments")
    public PageResponse<AppointmentResponse> patientHistory(
            @PathVariable Long patientId,
            @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(
                appointmentService.patientHistory(patientId, pageable), AppointmentResponse::from);
    }
}