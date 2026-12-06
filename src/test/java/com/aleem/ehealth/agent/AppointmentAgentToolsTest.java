package com.aleem.ehealth.agent;

import com.aleem.ehealth.account.Role;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.appointment.AvailabilityService;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.appointment.FreeSlot;
import com.aleem.ehealth.audit.AuditAction;
import com.aleem.ehealth.audit.AuditOutcome;
import com.aleem.ehealth.audit.AuditService;
import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.doctor.DoctorService;
import com.aleem.ehealth.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The tools are tested on their own, without any model:
// if a tool gives wrong answers, no prompt can fix the agent
class AppointmentAgentToolsTest {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final ClinicHours HOURS = new ClinicHours(INDIA, 9, 17, 30, DayOfWeek.SUNDAY, 30);
    private static final Clock SUNDAY_EVENING = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
    private static final CurrentUser PRIYA = new CurrentUser(10L, Role.PATIENT, null, 2L);

    private DoctorService doctorService;
    private AvailabilityService availabilityService;
    private AppointmentRepository appointments;
    private AuditService auditService;
    private AppointmentAgentTools tools;

    @BeforeEach
    void setUp() {
        doctorService = mock(DoctorService.class);
        availabilityService = mock(AvailabilityService.class);
        appointments = mock(AppointmentRepository.class);
        auditService = mock(AuditService.class);

        when(doctorService.get(2L)).thenReturn(new Doctor("Vikram", "Rao", "Dermatology", "rao@test.com", null));
        when(availabilityService.freeSlots(2L, MONDAY)).thenReturn(List.of(slotAt(9, 0), slotAt(10, 0)));

        tools = new AppointmentAgentTools(PRIYA, doctorService, availabilityService,
                appointments, auditService, HOURS, SUNDAY_EVENING);
    }

    private static FreeSlot slotAt(int hour, int minute) {
        Instant start = MONDAY.atTime(hour, minute).atZone(INDIA).toInstant();
        return new FreeSlot(start, start.plusSeconds(30 * 60), LocalTime.of(hour, minute));
    }

    @Test
    void findFreeSlotsListsTheLocalTimes() {
        String result = tools.findFreeSlots(2L, "2026-12-07");

        assertThat(result).contains("Monday 7 December 2026").contains("09:00, 10:00");
    }

    @Test
    void aBadDateBecomesAnErrorTheModelCanRead() {
        String result = tools.findFreeSlots(2L, "next monday");

        assertThat(result).startsWith("Error:").contains("2026-12-10");
    }

    @Test
    void proposingAFreeSlotPreparesButDoesNotBook() {
        String result = tools.proposeBooking(2L, "2026-12-07", "10:00");

        assertThat(result).contains("NOT booked");
        BookingProposal proposal = tools.proposal().orElseThrow();
        assertThat(proposal.doctorName()).isEqualTo("Dr. Vikram Rao");
        assertThat(proposal.startsAt()).isEqualTo(slotAt(10, 0).startsAt());
        assertThat(proposal.durationMinutes()).isEqualTo(30);
    }

    @Test
    void theProposalIsAlwaysForTheLoggedInPatient() {
        tools.proposeBooking(2L, "2026-12-07", "09:00");

        assertThat(tools.proposal().orElseThrow().patientId()).isEqualTo(2L);
    }

    @Test
    void proposingATimeThatIsNotFreePreparesNothing() {
        String result = tools.proposeBooking(2L, "2026-12-07", "11:00");

        assertThat(result).startsWith("Error:").contains("09:00, 10:00");
        assertThat(tools.proposal()).isEmpty();
    }

    @Test
    void readingMyAppointmentsIsWrittenToTheAuditLog() {
        when(appointments.findByPatientIdOrderByStartsAtDesc(eq(2L), any())).thenReturn(Page.empty());

        String result = tools.myAppointments();

        assertThat(result).isEqualTo("You have no upcoming appointments.");
        verify(auditService).record(PRIYA, AuditAction.VIEW_PATIENT_HISTORY, 2L, AuditOutcome.ALLOWED);
    }
}