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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.stream.Collectors.joining;

// The tools the appointment agent may call. One instance is created per request,
// for one logged-in patient, so no tool ever takes a patient id from the model.
// Tools return short plain text, and report problems as "Error: ..." text the
// model can read and recover from, instead of throwing.
// Anything exact (ids, dates, times) is checked here in Java, never trusted from the model.
public class AppointmentAgentTools {

    private static final Logger log = LoggerFactory.getLogger(AppointmentAgentTools.class);

    // Stops a confused model from calling tools in an endless loop
    static final int MAX_STEPS = 8;
    static final String TOO_MANY_STEPS =
            "Error: too many tool calls. Answer the patient now with what you already know.";

    private static final LocalTime NOON = LocalTime.NOON;

    // "10:00", "10:30 am", "4pm". A bare number like "10" doesn't count:
    // in "10 December" it is a date, not a time.
    private static final Pattern CLOCK_TIME = Pattern.compile(
            "\\b(\\d{1,2}):(\\d{2})\\s*(am|pm)?\\b|\\b(\\d{1,2})\\s*(am|pm)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_AND_TIME =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'at' HH:mm", Locale.ENGLISH);

    private final CurrentUser patient;
    private final String patientMessage;
    private final DoctorService doctorService;
    private final AvailabilityService availabilityService;
    private final AppointmentRepository appointments;
    private final AuditService auditService;
    private final ClinicHours hours;
    private final Clock clock;

    private final List<String> steps = new ArrayList<>();
    private final Set<Long> seenDoctorIds = new HashSet<>();
    private BookingProposal proposal;
    // The visit being moved, when the chat came from a reminder's "Reschedule", or null
    private final Appointment replacing;
    // The days the patient named ("next Sunday", "tomorrow"). When there are any,
    // a proposal may only use one of them: the model must never swap Sunday for Saturday.
    private final Set<LocalDate> askedDays;

    // What the last successful findFreeSlots call looked at (the whole day, unfiltered)
    private Long lastSlotsDoctorId;
    private LocalDate lastSlotsDay;
    private List<FreeSlot> lastSlots = List.of();

    AppointmentAgentTools(CurrentUser patient,
                          String patientMessage,
                          DoctorService doctorService,
                          AvailabilityService availabilityService,
                          AppointmentRepository appointments,
                          AuditService auditService,
                          ClinicHours hours,
                          Clock clock) {
        this(patient, patientMessage, doctorService, availabilityService, appointments, auditService,
                hours, clock, null);
    }

    AppointmentAgentTools(CurrentUser patient,
                          String patientMessage,
                          DoctorService doctorService,
                          AvailabilityService availabilityService,
                          AppointmentRepository appointments,
                          AuditService auditService,
                          ClinicHours hours,
                          Clock clock,
                          Appointment replacing) {
        this.replacing = replacing;
        if (replacing != null) {
            // The doctor of the visit being moved is already known: no search needed for them
            seenDoctorIds.add(replacing.getDoctor().getId());
        }
        this.patient = patient;
        this.patientMessage = patientMessage;
        this.doctorService = doctorService;
        this.availabilityService = availabilityService;
        this.appointments = appointments;
        this.auditService = auditService;
        this.hours = hours;
        this.clock = clock;
        this.askedDays = RelativeDates.datesIn(patientMessage, LocalDate.now(clock.withZone(hours.zone())));
    }

    @Tool(description = "Find doctors by name (e.g. Rao) or by specialization (e.g. Dermatology). "
            + "Returns each doctor's id, which the other tools need.")
    public String searchDoctors(
            @ToolParam(description = "A doctor's name or a specialization. Leave empty to list all doctors.",
                    required = false) String nameOrSpecialization) {
        if (overLimit("searchDoctors(" + nameOrSpecialization + ")")) {
            return TOO_MANY_STEPS;
        }
        List<Doctor> found = findDoctors(nameOrSpecialization);
        found.forEach(doctor -> seenDoctorIds.add(doctor.getId()));

        if (found.isEmpty()) {
            String all = doctorService.list(null, PageRequest.of(0, 50)).getContent().stream()
                    .map(Doctor::getSpecialization)
                    .distinct()
                    .sorted()
                    .collect(joining(", "));
            return "No doctors found for '%s'. Specializations we have: %s"
                    .formatted(nameOrSpecialization, all.isEmpty() ? "none" : all);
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
            @ToolParam(description = "Date in YYYY-MM-DD format, e.g. 2026-12-10") String date,
            @ToolParam(description = "morning or afternoon, if the patient asked for one. "
                    + "Leave empty for the whole day.", required = false) String partOfDay) {
        if (overLimit("findFreeSlots(" + doctorId + ", " + date + ", " + partOfDay + ")")) {
            return TOO_MANY_STEPS;
        }
        if (doctorId == null || date == null) {
            return "Error: both doctorId and date are needed.";
        }
        Optional<String> unknownDoctor = checkDoctorId(doctorId);
        if (unknownDoctor.isPresent()) {
            return unknownDoctor.get();
        }
        try {
            LocalDate day = LocalDate.parse(date.trim());
            List<FreeSlot> wholeDay = availabilityService.freeSlots(doctorId, day);
            lastSlotsDoctorId = doctorId;
            lastSlotsDay = day;
            lastSlots = wholeDay;

            List<FreeSlot> slots = onlyPartOfDay(wholeDay, partOfDay);
            String when = isBlank(partOfDay) ? "" : " " + partOfDay.trim().toLowerCase();

            if (slots.isEmpty()) {
                return "No free times%s on %s.".formatted(when, day.format(DAY));
            }
            return "Free times%s on %s: %s".formatted(when, day.format(DAY), times(slots));
        } catch (DateTimeParseException e) {
            return "Error: the date must look like 2026-12-10.";
        } catch (IllegalArgumentException | NotFoundException e) {
            return "Error: " + e.getMessage();
        }
    }

    @Tool(description = "List the patient's own upcoming scheduled appointments.")
    public String myAppointments() {
        if (overLimit("myAppointments()")) {
            return TOO_MANY_STEPS;
        }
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
            + "Only use a time that findFreeSlots returned AND that the patient chose. Call it only once.")
    public String proposeBooking(
            @ToolParam(description = "The doctor's id") Long doctorId,
            @ToolParam(description = "Date in YYYY-MM-DD format") String date,
            @ToolParam(description = "Start time in HH:MM format, e.g. 10:30") String time) {
        if (overLimit("proposeBooking(" + doctorId + ", " + date + ", " + time + ")")) {
            return TOO_MANY_STEPS;
        }
        if (doctorId == null || date == null || time == null) {
            return "Error: doctorId, date and time are all needed.";
        }
        Optional<String> unknownDoctor = checkDoctorId(doctorId);
        if (unknownDoctor.isPresent()) {
            return unknownDoctor.get();
        }
        try {
            LocalDate day = LocalDate.parse(date.trim());
            LocalTime start = LocalTime.parse(time.trim());
            if (!askedDays.isEmpty() && !askedDays.contains(day)) {
                return "Error: the patient asked for %s, not %s. Don't propose another day: tell them what is free on the day they asked for, or that the clinic is closed then."
                        .formatted(askedDays.stream().map(DAY::format).collect(joining(" or ")), day.format(DAY));
            }
            List<FreeSlot> slots = availabilityService.freeSlots(doctorId, day);

            Optional<FreeSlot> slot = slots.stream()
                    .filter(candidate -> candidate.localTime().equals(start))
                    .findFirst();
            if (slot.isEmpty()) {
                return "Error: %s is not free on %s. Free times: %s".formatted(
                        start, day.format(DAY), slots.isEmpty() ? "none" : times(slots));
            }
            if (!timesIn(patientMessage).contains(start)) {
                return "Error: the patient has not chosen %s. Show them the free times and ask them to choose."
                        .formatted(start);
            }

            proposal = buildProposal(doctorId, day, slot.get());
            if (replacing != null) {
                return "Prepared, NOT moved yet: %s on %s at %s, replacing the old visit. Ask the patient to press Confirm move."
                        .formatted(proposal.doctorName(), day.format(DAY), start);
            }
            return "Prepared, NOT booked yet: %s on %s at %s. Ask the patient to press Confirm."
                    .formatted(proposal.doctorName(), day.format(DAY), start);
        } catch (DateTimeParseException e) {
            return "Error: use YYYY-MM-DD for the date and HH:MM for the time.";
        } catch (IllegalArgumentException | NotFoundException e) {
            return "Error: " + e.getMessage();
        }
    }

    // Called by the service after the model has finished.
    // If the model found the exact time the patient wrote, but stopped to ask
    // instead of proposing, Java finishes that step. Nothing is booked:
    // the patient still has to press Confirm.
    boolean completeProposalIfChosen() {
        if (proposal != null) {
            return false;
        }
        // The model found the doctor but stopped before looking at free times. If the patient
        // named exactly one day and the search found exactly one doctor, Java looks itself.
        if (lastSlotsDay == null) {
            if (seenDoctorIds.size() != 1 || askedDays.size() != 1 || timesIn(patientMessage).size() != 1) {
                return false;
            }
            Long doctorId = seenDoctorIds.iterator().next();
            LocalDate day = askedDays.iterator().next();
            try {
                lastSlots = availabilityService.freeSlots(doctorId, day);
            } catch (IllegalArgumentException | NotFoundException e) {
                return false; // a past date, too far ahead, or an unknown doctor
            }
            lastSlotsDoctorId = doctorId;
            lastSlotsDay = day;
            steps.add("findFreeSlots(%d, %s) [by the system]".formatted(doctorId, day));
        }
        // The model looked at a day the patient never named: don't turn that into a proposal
        if (!askedDays.isEmpty() && !askedDays.contains(lastSlotsDay)) {
            return false;
        }
        Set<LocalTime> chosen = timesIn(patientMessage);
        if (chosen.size() != 1) {
            return false;
        }
        LocalTime time = chosen.iterator().next();
        Optional<FreeSlot> slot = lastSlots.stream()
                .filter(candidate -> candidate.localTime().equals(time))
                .findFirst();
        if (slot.isEmpty()) {
            return false;
        }
        proposal = buildProposal(lastSlotsDoctorId, lastSlotsDay, slot.get());
        steps.add("proposeBooking(%d, %s, %s) [completed by the system]"
                .formatted(lastSlotsDoctorId, lastSlotsDay, time));
        log.info("Agent proposal completed by the system for doctor {} on {} at {}",
                lastSlotsDoctorId, lastSlotsDay, time);
        return true;
    }

    // Added to the patient's message when a visit is being moved, or empty
    String reschedulingNote() {
        if (replacing == null) {
            return "";
        }
        var doctor = replacing.getDoctor();
        return "\n\n(Rescheduling: the patient is moving their visit with Dr. %s %s (doctor id %d) on %s. "
                .formatted(doctor.getFirstName(), doctor.getLastName(), doctor.getId(),
                        replacing.getStartsAt().atZone(hours.zone()).format(DAY_AND_TIME))
                + "Find a new time, with the same doctor unless the patient asks for another, and propose it "
                + "with proposeBooking. The old visit is replaced only when the patient confirms.)";
    }

    // What the agent prepared during this request, if anything
    public Optional<BookingProposal> proposal() {
        return Optional.ofNullable(proposal);
    }

    // Every tool call made during this request, in order
    public List<String> steps() {
        return List.copyOf(steps);
    }

    // Every clock time written in a text: "10:00", "10:30 am", "4pm" -> 10:00, 10:30, 16:00
    public static Set<LocalTime> timesIn(String text) {
        Set<LocalTime> found = new HashSet<>();
        Matcher matcher = CLOCK_TIME.matcher(text);
        while (matcher.find()) {
            boolean withMinutes = matcher.group(1) != null;
            int hour = Integer.parseInt(withMinutes ? matcher.group(1) : matcher.group(4));
            int minute = withMinutes ? Integer.parseInt(matcher.group(2)) : 0;
            String amPm = withMinutes ? matcher.group(3) : matcher.group(5);

            if (amPm != null) {
                boolean pm = amPm.equalsIgnoreCase("pm");
                if (hour == 12) {
                    hour = pm ? 12 : 0;
                } else if (pm) {
                    hour += 12;
                }
            }
            if (hour < 24 && minute < 60) {
                found.add(LocalTime.of(hour, minute));
            }
        }
        return found;
    }

    private BookingProposal buildProposal(Long doctorId, LocalDate day, FreeSlot slot) {
        Doctor doctor = doctorService.get(doctorId);
        String doctorName = "Dr. " + doctor.getFirstName() + " " + doctor.getLastName();
        return new BookingProposal(patient.patientId(), doctorId, doctorName,
                slot.startsAt(), hours.slotMinutes(), day, slot.localTime(),
                replacing == null ? null : replacing.getId(),
                replacing == null ? null : replacing.getStartsAt());
    }

    // Models sometimes copy the wrong id from an earlier result.
    // Only ids that searchDoctors actually returned in this request are accepted.
    private Optional<String> checkDoctorId(Long doctorId) {
        if (seenDoctorIds.contains(doctorId)) {
            return Optional.empty();
        }
        if (seenDoctorIds.isEmpty()) {
            return Optional.of("Error: call searchDoctors first, then use a doctor id from its results.");
        }
        return Optional.of("Error: doctor id %d was not in your searchDoctors results. Use one of these ids: %s"
                .formatted(doctorId, new TreeSet<>(seenDoctorIds)));
    }

        private List<Doctor> findDoctors(String text) {
        if (isBlank(text)) {
            return doctorService.list(null, PageRequest.of(0, 10, Sort.by("lastName"))).getContent();
        }
        // "Dr. Rao" -> "Rao"
        String cleaned = text.trim().replaceFirst("(?i)^dr\\.?\\s+", "");
        List<Doctor> found = doctorService.search(cleaned);
        if (!found.isEmpty() || !cleaned.contains(" ")) {
            return found;
        }
        // "Vikram Rao" doesn't fit inside one column, so try each word.
        // Keyed by email (always unique) so a doctor found twice is listed once.
        Map<String, Doctor> byEmail = new LinkedHashMap<>();
        for (String word : cleaned.split("\\s+")) {
            for (Doctor doctor : doctorService.search(word)) {
                byEmail.putIfAbsent(doctor.getEmail(), doctor);
            }
        }
        return List.copyOf(byEmail.values());
    }

    // Morning = before 12:00, afternoon = from 12:00. Anything else keeps the whole day.
    private static List<FreeSlot> onlyPartOfDay(List<FreeSlot> slots, String partOfDay) {
        if (isBlank(partOfDay)) {
            return slots;
        }
        return switch (partOfDay.trim().toLowerCase()) {
            case "morning" -> slots.stream().filter(slot -> slot.localTime().isBefore(NOON)).toList();
            case "afternoon" -> slots.stream().filter(slot -> !slot.localTime().isBefore(NOON)).toList();
            default -> slots;
        };
    }

    private boolean overLimit(String step) {
        steps.add(step);
        // Tool names, doctor ids and dates only: nothing about the patient's health
        log.info("Agent tool call {}: {}", steps.size(), step);
        return steps.size() > MAX_STEPS;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static String times(List<FreeSlot> slots) {
        return slots.stream().map(slot -> slot.localTime().toString()).collect(joining(", "));
    }
}