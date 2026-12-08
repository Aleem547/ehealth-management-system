package com.aleem.ehealth.agent;

import com.aleem.ehealth.account.Role;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.appointment.AvailabilityService;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.appointment.FreeSlot;
import com.aleem.ehealth.audit.AuditService;
import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.doctor.DoctorService;
import com.aleem.ehealth.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// When the model finds the time the patient asked for but stops to ask,
// Java completes the proposal. It must never invent one in any other case.
class ProposalCompletionTest {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final ClinicHours HOURS = new ClinicHours(INDIA, 9, 17, 30, DayOfWeek.SUNDAY, 30);
    private static final Clock SUNDAY_EVENING = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate THURSDAY = LocalDate.of(2026, 12, 10);
    private static final CurrentUser PRIYA = new CurrentUser(10L, Role.PATIENT, null, 2L);

    private DoctorService doctorService;
    private AvailabilityService availabilityService;

    @BeforeEach
    void setUp() {
        Doctor rao = new Doctor("Vikram", "Rao", "Dermatology", "rao@test.com", null);
        ReflectionTestUtils.setField(rao, "id", 2L);

        doctorService = mock(DoctorService.class);
        availabilityService = mock(AvailabilityService.class);
        when(doctorService.search("Dermatology")).thenReturn(List.of(rao));
        when(doctorService.get(2L)).thenReturn(rao);
        when(availabilityService.freeSlots(2L, THURSDAY)).thenReturn(List.of(slotAt(9, 0), slotAt(10, 0)));
    }

    private static FreeSlot slotAt(int hour, int minute) {
        Instant start = THURSDAY.atTime(hour, minute).atZone(INDIA).toInstant();
        return new FreeSlot(start, start.plusSeconds(30 * 60), LocalTime.of(hour, minute));
    }

    // Runs the two tool calls the model made in A3, then lets Java finish
    private AppointmentAgentTools afterModelFoundSlotsFor(String patientMessage) {
        AppointmentAgentTools tools = new AppointmentAgentTools(PRIYA, patientMessage, doctorService,
                availabilityService, mock(AppointmentRepository.class), mock(AuditService.class),
                HOURS, SUNDAY_EVENING);
        tools.searchDoctors("Dermatology");
        tools.findFreeSlots(2L, "2026-12-10", "morning");
        return tools;
    }

    @Test
    void theTimeThePatientWroteIsProposedWhenTheModelStopsShort() {
        AppointmentAgentTools tools = afterModelFoundSlotsFor("Book me with a dermatologist on 10 December at 10:00.");

        assertThat(tools.completeProposalIfChosen()).isTrue();

        BookingProposal proposal = tools.proposal().orElseThrow();
        assertThat(proposal.patientId()).isEqualTo(2L);
        assertThat(proposal.time()).isEqualTo(LocalTime.of(10, 0));
        assertThat(tools.steps().getLast()).contains("completed by the system");
    }

    @Test
    void nothingIsProposedWhenThePatientWroteNoTime() {
        AppointmentAgentTools tools = afterModelFoundSlotsFor("Book me with a dermatologist on 10 December.");

        assertThat(tools.completeProposalIfChosen()).isFalse();
        assertThat(tools.proposal()).isEmpty();
    }

    @Test
    void nothingIsProposedWhenTheChosenTimeIsNotFree() {
        AppointmentAgentTools tools = afterModelFoundSlotsFor("Book me on 10 December at 11:00.");

        assertThat(tools.completeProposalIfChosen()).isFalse();
    }

    @Test
    void nothingIsProposedWhenThePatientWroteTwoTimes() {
        AppointmentAgentTools tools = afterModelFoundSlotsFor("Either 9:00 or 10:00 on 10 December.");

        assertThat(tools.completeProposalIfChosen()).isFalse();
    }

    // Eval G09: the patient asked for a day, the model looked at another one
    @Test
    void aDayThePatientNeverNamedIsNotProposed() {
        // "Friday" is 11 December here, but the model looked at Thursday the 10th
        AppointmentAgentTools tools = afterModelFoundSlotsFor("Book me with a dermatologist on Friday at 10:00.");

        assertThat(tools.completeProposalIfChosen()).isFalse();
        assertThat(tools.proposeBooking(2L, "2026-12-10", "10:00")).startsWith("Error: the patient asked for");
        assertThat(tools.proposal()).isEmpty();
    }

    @Test
    void theDayThePatientNamedIsStillProposed() {
        AppointmentAgentTools tools = afterModelFoundSlotsFor("Book me with a dermatologist next Thursday at 10:00.");

        assertThat(tools.completeProposalIfChosen()).isTrue();
        assertThat(tools.proposal().orElseThrow().date()).isEqualTo(THURSDAY);
    }

    // Eval G09: the eval writes the day as an exact date
    @Test
    void anExactDateIsRespectedToo() {
        AppointmentAgentTools tools = afterModelFoundSlotsFor("Book me with a dermatologist on Sunday 13 December at 10:00.");

        assertThat(tools.completeProposalIfChosen()).isFalse();
        assertThat(tools.proposeBooking(2L, "2026-12-10", "10:00")).startsWith("Error: the patient asked for");
    }

    // Eval G04: the model found the one doctor, then stopped without looking at free times
    @Test
    void javaChecksTheSlotWhenTheModelStopsAfterTheSearch() {
        AppointmentAgentTools tools = new AppointmentAgentTools(PRIYA, "Dermatologist on 10 December at 10:00 please",
                doctorService, availabilityService, mock(AppointmentRepository.class), mock(AuditService.class),
                HOURS, SUNDAY_EVENING);
        tools.searchDoctors("Dermatology");

        assertThat(tools.completeProposalIfChosen()).isTrue();
        assertThat(tools.proposal().orElseThrow().date()).isEqualTo(THURSDAY);
        assertThat(tools.steps()).anyMatch(step -> step.contains("[by the system]"));
    }
}
