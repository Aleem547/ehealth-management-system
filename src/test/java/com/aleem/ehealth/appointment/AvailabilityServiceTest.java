package com.aleem.ehealth.appointment;

import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.doctor.DoctorService;
import com.aleem.ehealth.patient.Gender;
import com.aleem.ehealth.patient.Patient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// No database and no Spring: the repository and doctor service are replaced by mocks,
// and the clock is fixed, so every run gives the same answer
class AvailabilityServiceTest {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final ClinicHours HOURS = new ClinicHours(INDIA, 9, 17, 30, DayOfWeek.SUNDAY, 30);

    // Sunday 6 Dec 2026, 17:30 in India
    private static final Clock SUNDAY_EVENING = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);

    private final Doctor doctor = new Doctor("Vikram", "Rao", "Dermatology", "rao@test.com", null);
    private final Patient patient = new Patient("Priya", "Sharma", LocalDate.of(1996, 8, 21), Gender.FEMALE, "9822245678");

    private AppointmentRepository appointments;
    private DoctorService doctorService;

    @BeforeEach
    void setUp() {
        appointments = mock(AppointmentRepository.class);
        doctorService = mock(DoctorService.class);
        when(doctorService.get(2L)).thenReturn(doctor);
    }

    private AvailabilityService serviceAt(Clock clock) {
        return new AvailabilityService(appointments, doctorService, HOURS, clock);
    }

    private void doctorHas(Appointment... booked) {
        when(appointments.findByDoctorIdAndStartsAtBetweenOrderByStartsAt(eq(2L), any(), any()))
                .thenReturn(List.of(booked));
    }

    private Appointment bookedAt(int hour, int minute) {
        Instant start = MONDAY.atTime(hour, minute).atZone(INDIA).toInstant();
        return new Appointment(patient, doctor, start, start.plusSeconds(30 * 60), null);
    }

    @Test
    void anEmptyDayHasSixteenSlotsFromNineToFourThirty() {
        doctorHas();

        List<FreeSlot> slots = serviceAt(SUNDAY_EVENING).freeSlots(2L, MONDAY);

        assertThat(slots).hasSize(16);
        assertThat(slots.getFirst().localTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(slots.getLast().localTime()).isEqualTo(LocalTime.of(16, 30));
    }

    @Test
    void aBookedSlotIsNotOffered() {
        doctorHas(bookedAt(10, 0));

        List<FreeSlot> slots = serviceAt(SUNDAY_EVENING).freeSlots(2L, MONDAY);

        assertThat(slots).hasSize(15);
        assertThat(slots).extracting(FreeSlot::localTime).doesNotContain(LocalTime.of(10, 0));
    }

    @Test
    void aCancelledAppointmentFreesItsSlot() {
        Appointment cancelled = bookedAt(10, 0);
        cancelled.cancel();
        doctorHas(cancelled);

        assertThat(serviceAt(SUNDAY_EVENING).freeSlots(2L, MONDAY)).hasSize(16);
    }

    @Test
    void anAppointmentAcrossTwoSlotsBlocksBoth() {
        doctorHas(bookedAt(10, 15)); // 10:15 to 10:45 overlaps 10:00 and 10:30

        List<FreeSlot> slots = serviceAt(SUNDAY_EVENING).freeSlots(2L, MONDAY);

        assertThat(slots).extracting(FreeSlot::localTime)
                .doesNotContain(LocalTime.of(10, 0), LocalTime.of(10, 30));
    }

    @Test
    void theClinicIsClosedOnSundays() {
        LocalDate nextSunday = LocalDate.of(2026, 12, 13);

        assertThat(serviceAt(SUNDAY_EVENING).freeSlots(2L, nextSunday)).isEmpty();
    }

    @Test
    void slotsThatHaveAlreadyStartedTodayAreHidden() {
        doctorHas();
        Clock mondayElevenAm = Clock.fixed(Instant.parse("2026-12-07T05:30:00Z"), ZoneOffset.UTC);

        List<FreeSlot> slots = serviceAt(mondayElevenAm).freeSlots(2L, MONDAY);

        assertThat(slots.getFirst().localTime()).isEqualTo(LocalTime.of(11, 0));
        assertThat(slots).hasSize(12);
    }

    @Test
    void aDateInThePastIsRejected() {
        assertThatThrownBy(() -> serviceAt(SUNDAY_EVENING).freeSlots(2L, LocalDate.of(2026, 12, 5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aDateMoreThanThirtyDaysAheadIsRejected() {
        assertThatThrownBy(() -> serviceAt(SUNDAY_EVENING).freeSlots(2L, LocalDate.of(2027, 1, 6)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("30 days");
    }
}