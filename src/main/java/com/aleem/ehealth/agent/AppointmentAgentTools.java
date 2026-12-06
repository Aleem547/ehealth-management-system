package com.aleem.ehealth.agent;

import com.aleem.ehealth.appointment.Appointment;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.appointment.AppointmentStatus;
import com.aleem.ehealth.appointment.AvailabilityService;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.appointment.FreeSlot;
import com.aleem.ehealth.audit.AuditAction;
import com.aleem.ehealth.audit.AuditOutcome;
import com.aleem.ehealth.audit.AuditService;
import com.aleem.ehealth.common.NotFoundException;
import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.doctor.DoctorService;
import com.aleem.ehealth.security.CurrentUser;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static java.util.stream.Collectors.joining;

// The tools the appointment agent may call. One instance is created per request,
// for one logged-in patient, so no tool ever takes a patient id from the model.
// Tools return short plain text, and report problems as "Error: ..." text the
// model can read and recover from, instead of throwing.
public class AppointmentAgentTools {

    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_AND_TIME =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'at' HH:mm", Locale.ENGLISH);

    private final CurrentUser patient;
    private final DoctorService doctorService;
    private final AvailabilityService availabilityService;
    private final AppointmentRepository appointments;
    private final AuditService auditService;
    private final ClinicHours hours;
    private final Clock clock;

    private BookingProposal proposal;

    AppointmentAgentTools(CurrentUser patient,
                          DoctorService doctorService,
                          AvailabilityService availabilityService,
                          AppointmentRepository appointments,
                          AuditService auditService,
                          ClinicHours hours,
                          Clock clock) {
        this.patient = patient;
        this.doctorService = doctorService;
        this.availabilityService = availabilityService;
        this.appointments = appointments;
        this.auditService = auditService;
        this.hours = hours;
        this.clock = clock;
    }

    @Tool(description = "Find doctors by specialization, for example Cardiology or Dermatology. "
            + "Returns each doctor's id, which the other tools need.")
    public String searchDoctors(
            @ToolParam(description = "Specialization, e.g. Dermatology. Leave empty to list all doctors.",
                    required = false) String specialization) {
        List<Doctor> found = doctorService
                .list(specialization, PageRequest.of(0, 10, Sort.by("lastName")))
                .getContent();

        if (found.isEmpty()) {
            String all = doctorService.list(null, PageRequest.of(0, 50)).getContent().stream()
                    .map(Doctor::getSpecialization)
                    .distinct()
                    .sorted()
                    .collect(joining(", "));
            return "No doctors found for '%s'. Specializations we have: %s"
                    .formatted(specialization, all.isEmpty() ? "none" : all);
        }
        return found.stream()
                .map(doctor -> "doctor id %d: Dr. %s %s (%s)".formatted(
                        doctor.getId(), doctor.getFirstName(), doctor.getLastName(), doctor.getSpecialization()))
                .collect(joining("\n"));
    }

    @Tool(description = "List the free appointment times for one doctor on one date. "
            + "Times are local hospital times.")
    public String findFreeSlots(
            @ToolParam(description = "The doctor's id from searchDoctors") Long doctorId,
            @ToolParam(description = "Date in YYYY-MM-DD format, e.g. 2026-12-10") String date) {
        if (doctorId == null || date == null) {
            return "Error: both doctorId and date are needed.";
        }
        try {
            LocalDate day = LocalDate.parse(date.trim());
            List<FreeSlot> slots = availabilityService.freeSlots(doctorId, day);
            if (slots.isEmpty()) {
                return "No free times on " + day.format(DAY) + ".";
            }
            return "Free times on %s: %s".formatted(day.format(DAY), times(slots));
        } catch (DateTimeParseException e) {
            return "Error: the date must look like 2026-12-10.";
        } catch (IllegalArgumentException | NotFoundException e) {
            return "Error: " + e.getMessage();
        }
    }

    @Tool(description = "List the patient's own upcoming scheduled appointments.")
    public String myAppointments() {
        // The patient is looking at their own records: logged like any other look
        auditService.record(patient, AuditAction.VIEW_PATIENT_HISTORY, patient.patientId(), AuditOutcome.ALLOWED);

        Instant now = clock.instant();
        List<Appointment> upcoming = appointments
                .findByPatientIdOrderByStartsAtDesc(patient.patientId(), PageRequest.of(0, 20))
                .getContent().stream()
                .filter(appointment -> appointment.getStatus() == AppointmentStatus.SCHEDULED)
                .filter(appointment -> appointment.getStartsAt().isAfter(now))
                .sorted(Comparator.comparing(Appointment::getStartsAt))
                .toList();

        if (upcoming.isEmpty()) {
            return "You have no upcoming appointments.";
        }
        return upcoming.stream()
                .map(appointment -> "appointment id %d: %s with Dr. %s %s".formatted(
                        appointment.getId(),
                        appointment.getStartsAt().atZone(hours.zone()).format(DAY_AND_TIME),
                        appointment.getDoctor().getFirstName(),
                        appointment.getDoctor().getLastName()))
                .collect(joining("\n"));
    }

    @Tool(description = "Prepare a booking for the patient to confirm. This does NOT book anything. "
            + "Only use a time that findFreeSlots returned.")
    public String proposeBooking(
            @ToolParam(description = "The doctor's id") Long doctorId,
            @ToolParam(description = "Date in YYYY-MM-DD format") String date,
            @ToolParam(description = "Start time in HH:MM format, e.g. 10:30") String time) {
        if (doctorId == null || date == null || time == null) {
            return "Error: doctorId, date and time are all needed.";
        }
        try {
            LocalDate day = LocalDate.parse(date.trim());
            LocalTime start = LocalTime.parse(time.trim());
            Doctor doctor = doctorService.get(doctorId);
            List<FreeSlot> slots = availabilityService.freeSlots(doctorId, day);

            Optional<FreeSlot> slot = slots.stream()
                    .filter(candidate -> candidate.localTime().equals(start))
                    .findFirst();
            if (slot.isEmpty()) {
                return "Error: %s is not free on %s. Free times: %s".formatted(
                        start, day.format(DAY), slots.isEmpty() ? "none" : times(slots));
            }

            String doctorName = "Dr. " + doctor.getFirstName() + " " + doctor.getLastName();
            proposal = new BookingProposal(patient.patientId(), doctorId, doctorName,
                    slot.get().startsAt(), hours.slotMinutes(), day, start);
            return "Prepared, NOT booked yet: %s on %s at %s. Ask the patient to press Confirm."
                    .formatted(doctorName, day.format(DAY), start);
        } catch (DateTimeParseException e) {
            return "Error: use YYYY-MM-DD for the date and HH:MM for the time.";
        } catch (IllegalArgumentException | NotFoundException e) {
            return "Error: " + e.getMessage();
        }
    }

    // What the agent prepared during this conversation turn, if anything
    public Optional<BookingProposal> proposal() {
        return Optional.ofNullable(proposal);
    }

    private static String times(List<FreeSlot> slots) {
        return slots.stream().map(slot -> slot.localTime().toString()).collect(joining(", "));
    }
}