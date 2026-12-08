package com.aleem.ehealth.reminder;

import com.aleem.ehealth.appointment.Appointment;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.appointment.AppointmentStatus;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import com.aleem.ehealth.security.AccessGuard;
import com.aleem.ehealth.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;

// Reminders are plain code, not AI: they must arrive on time, every time.
// The AI comes in afterwards, when the patient chooses to reschedule.
@Service
@Transactional(readOnly = true)
public class ReminderService {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);
    // A doctor can't press "Send reminder" again and again
    private static final Duration MANUAL_COOLDOWN = Duration.ofHours(1);

    private final ReminderRepository reminders;
    private final AppointmentRepository appointments;
    private final AccessGuard accessGuard;
    private final ClinicHours hours;
    private final Clock clock;
    private final Duration ahead;

    public ReminderService(ReminderRepository reminders,
                           AppointmentRepository appointments,
                           AccessGuard accessGuard,
                           ClinicHours hours,
                           Clock clock,
                           @Value("${app.reminders.ahead:PT24H}") Duration ahead) {
        this.reminders = reminders;
        this.appointments = appointments;
        this.accessGuard = accessGuard;
        this.hours = hours;
        this.clock = clock;
        this.ahead = ahead;
    }

    // Called by the scheduler: every scheduled visit in the next 24 hours gets one reminder.
    // Running it twice changes nothing. Returns how many reminders were created.
    @Transactional
    public int createDueReminders() {
        Instant now = clock.instant();
        List<Appointment> soon = appointments.findByStatusAndStartsAtBetween(
                AppointmentStatus.SCHEDULED, now, now.plus(ahead));
        if (soon.isEmpty()) {
            return 0;
        }
        Set<Long> alreadyReminded = reminders.findRemindedAppointmentIds(
                soon.stream().map(Appointment::getId).toList());

        List<Reminder> created = soon.stream()
                .filter(visit -> !alreadyReminded.contains(visit.getId()))
                .map(visit -> new Reminder(visit, ReminderKind.AUTO, messageFor(visit, now)))
                .toList();
        reminders.saveAll(created);
        return created.size();
    }

    @Transactional
    public ReminderResponse sendManual(Long appointmentId) {
        Appointment visit = appointments.findWithPeopleById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment " + appointmentId + " not found"));
        accessGuard.requireCanRemind(visit);

        Instant now = clock.instant();
        if (visit.getStatus() != AppointmentStatus.SCHEDULED || !visit.getStartsAt().isAfter(now)) {
            throw new ConflictException("Only upcoming scheduled visits can get a reminder");
        }
        if (reminders.existsByAppointmentIdAndKindAndCreatedAtAfter(
                appointmentId, ReminderKind.MANUAL, now.minus(MANUAL_COOLDOWN))) {
            throw new ConflictException("A reminder for this visit was sent less than an hour ago");
        }
        return ReminderResponse.from(reminders.save(new Reminder(visit, ReminderKind.MANUAL, messageFor(visit, now))));
    }

    // The logged-in patient's own reminders, newest first
    public List<ReminderResponse> mine() {
        CurrentUser user = requirePatient();
        return reminders.findTop30ByPatientIdOrderByCreatedAtDesc(user.patientId()).stream()
                .map(ReminderResponse::from)
                .toList();
    }

    @Transactional
    public void markRead(Long reminderId) {
        CurrentUser user = requirePatient();
        Reminder reminder = reminders.findById(reminderId)
                // Someone else's reminder looks exactly like a missing one: no hint that it exists
                .filter(r -> r.getPatientId().equals(user.patientId()))
                .orElseThrow(() -> new NotFoundException("Reminder " + reminderId + " not found"));
        reminder.markRead(clock.instant());
    }

    // "Your visit with Dr. Rahul Verma is tomorrow at 11:00."
    private String messageFor(Appointment visit, Instant now) {
        ZonedDateTime starts = visit.getStartsAt().atZone(hours.zone());
        LocalDate today = now.atZone(hours.zone()).toLocalDate();
        String when;
        if (starts.toLocalDate().equals(today)) {
            when = "today";
        } else if (starts.toLocalDate().equals(today.plusDays(1))) {
            when = "tomorrow";
        } else {
            when = "on " + DAY.format(starts);
        }
        var doctor = visit.getDoctor();
        return "Your visit with Dr. %s %s is %s at %s.".formatted(
                doctor.getFirstName(), doctor.getLastName(), when, TIME.format(starts));
    }

    private CurrentUser requirePatient() {
        CurrentUser user = accessGuard.currentUser();
        if (user.patientId() == null) {
            throw new AccessDeniedException("Only patients have reminders");
        }
        return user;
    }
}
