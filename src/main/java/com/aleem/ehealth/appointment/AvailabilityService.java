package com.aleem.ehealth.appointment;

import com.aleem.ehealth.doctor.DoctorService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
@EnableConfigurationProperties(ClinicHours.class)
public class AvailabilityService {

    // Our longest appointment is 120 minutes, so an appointment that started up to
    // 2 hours before opening time could still overlap the first slot
    private static final Duration LONGEST_APPOINTMENT = Duration.ofMinutes(120);

    private final AppointmentRepository appointments;
    private final DoctorService doctorService;
    private final ClinicHours hours;
    private final Clock clock;

    public AvailabilityService(AppointmentRepository appointments,
                               DoctorService doctorService,
                               ClinicHours hours,
                               Clock clock) {
        this.appointments = appointments;
        this.doctorService = doctorService;
        this.hours = hours;
        this.clock = clock;
    }

    public List<FreeSlot> freeSlots(Long doctorId, LocalDate date) {
        LocalDate today = LocalDate.now(clock.withZone(hours.zone()));
        if (date.isBefore(today)) {
            throw new IllegalArgumentException("That date is in the past");
        }
        if (date.isAfter(today.plusDays(hours.maxDaysAhead()))) {
            throw new IllegalArgumentException(
                    "Appointments can be booked at most " + hours.maxDaysAhead() + " days ahead");
        }
        doctorService.get(doctorId); // a clear 404 if the doctor doesn't exist

        if (date.getDayOfWeek() == hours.closedDay()) {
            return List.of();
        }

        ZonedDateTime opens = date.atTime(hours.opensAtHour(), 0).atZone(hours.zone());
        ZonedDateTime closes = date.atTime(hours.closesAtHour(), 0).atZone(hours.zone());

        // One query for the whole day, then everything else happens in memory
        List<Appointment> booked = appointments
                .findByDoctorIdAndStartsAtBetweenOrderByStartsAt(
                        doctorId, opens.toInstant().minus(LONGEST_APPOINTMENT), closes.toInstant())
                .stream()
                .filter(appointment -> appointment.getStatus() == AppointmentStatus.SCHEDULED)
                .toList();

        Instant now = clock.instant();
        Duration slotLength = Duration.ofMinutes(hours.slotMinutes());
        List<FreeSlot> free = new ArrayList<>();

        for (ZonedDateTime start = opens; !start.plus(slotLength).isAfter(closes); start = start.plus(slotLength)) {
            Instant slotStart = start.toInstant();
            Instant slotEnd = slotStart.plus(slotLength);

            boolean alreadyStarted = slotStart.isBefore(now);
            boolean taken = booked.stream().anyMatch(appointment ->
                    appointment.getStartsAt().isBefore(slotEnd) && slotStart.isBefore(appointment.getEndsAt()));

            if (!alreadyStarted && !taken) {
                free.add(new FreeSlot(slotStart, slotEnd, start.toLocalTime()));
            }
        }
        return free;
    }
}