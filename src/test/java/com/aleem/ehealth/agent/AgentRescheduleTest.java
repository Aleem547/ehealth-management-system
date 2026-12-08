package com.aleem.ehealth.agent;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import com.aleem.ehealth.account.Role;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import com.aleem.ehealth.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// The reminder's "Reschedule with AI" path, without a model: the tools are called directly
class AgentRescheduleTest extends IntegrationTestBase {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private AppointmentAgentToolsFactory toolsFactory;

    private ApiClient api;
    private String adminToken;
    private Long doctorId;
    private Long patientId;
    private String patientToken;
    private LocalDate monday;
    private Long visitId;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();
        doctorId = api.post("/doctors", adminToken, Map.of(
                "firstName", "Test", "lastName", "Doctor", "specialization", "Orthopedics",
                "email", "doctor-" + UUID.randomUUID() + "@test.local", "password", "Doctor@12345")).number("id");
        Response patient = newPatient();
        patientId = patient.number("patientId");
        patientToken = patient.token();
        monday = LocalDate.now(INDIA).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        visitId = api.post("/appointments", patientToken, Map.of(
                "patientId", patientId, "doctorId", doctorId,
                "startsAt", monday.atTime(LocalTime.of(10, 0)).atZone(INDIA).toInstant().toString(),
                "durationMinutes", 30)).number("id");
    }

    @Test
    void aProposalMadeWhileReschedulingMovesTheVisitWhenConfirmed() {
        AppointmentAgentTools tools = toolsFactory.forPatient(patient(), "Monday at 11:00 please", visitId);

        // The doctor of the visit being moved is known without a search
        tools.findFreeSlots(doctorId, monday.toString(), null);
        assertThat(tools.proposeBooking(doctorId, monday.toString(), "11:00")).contains("NOT moved", "Confirm move");
        BookingProposal proposal = tools.proposal().orElseThrow();
        assertThat(proposal.replacesAppointmentId()).isEqualTo(visitId);
        assertThat(tools.reschedulingNote()).contains("Rescheduling", "doctor id " + doctorId);

        // Confirm = the reschedule endpoint, with exactly the proposal's values
        Response moved = api.post("/appointments/" + proposal.replacesAppointmentId() + "/reschedule", patientToken,
                Map.of("doctorId", proposal.doctorId(), "startsAt", proposal.startsAt().toString(),
                        "durationMinutes", proposal.durationMinutes()));
        assertThat(moved.status()).isEqualTo(200);
        assertThat(api.get("/appointments/" + visitId, patientToken).body().get("status")).isEqualTo("CANCELLED");
    }

    @Test
    void anotherPatientsVisitCantBeTheOneBeingMoved() {
        CurrentUser stranger = new CurrentUser(0L, Role.PATIENT, null, newPatient().number("patientId"));

        assertThatThrownBy(() -> toolsFactory.forPatient(stranger, "Move it", visitId))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void aCancelledVisitCantBeMovedByTheAgent() {
        api.post("/appointments/" + visitId + "/cancel", patientToken, Map.of());

        assertThatThrownBy(() -> toolsFactory.forPatient(patient(), "Move it", visitId))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void theChatHistoryComesBeforeTheNewMessage() {
        String text = AppointmentAgentService.withHistory(List.of(
                new AgentRequest.Turn("PATIENT", "Book Dr. Verma"),
                new AgentRequest.Turn("ASSISTANT", "Which day?")));

        assertThat(text).startsWith("Earlier in this chat:")
                .contains("Patient: Book Dr. Verma", "Assistant: Which day?")
                .endsWith("The patient now writes:\n");
        assertThat(AppointmentAgentService.withHistory(List.of())).isEmpty();
    }

    @Test
    void aPromiseInsteadOfAnAnswerIsRecognised() {
        // Eval G04: the model announced its next step instead of taking it
        assertThat(AppointmentAgentService.onlyAnnouncesWork(
                "Let's find Dr. Mehta first. I'll search for the doctor and then check if 11:30 is available.")).isTrue();
        assertThat(AppointmentAgentService.onlyAnnouncesWork("I need to find Dr. Mehta first.")).isTrue();
        // A real answer is left alone
        assertThat(AppointmentAgentService.onlyAnnouncesWork(
                "Dr. Rao is free on Monday at 09:00, 10:00 and 14:00. Which time suits you?")).isFalse();
    }

    private CurrentUser patient() {
        return new CurrentUser(0L, Role.PATIENT, null, patientId);
    }

    private Response newPatient() {
        Map<String, Object> p = Map.of(
                "firstName", "Test", "lastName", "Patient", "dateOfBirth", "1995-01-01", "gender", "FEMALE",
                "email", "patient-" + UUID.randomUUID() + "@test.local", "phone", "9000000000");
        return api.post("/auth/register", null, Map.of("patient", p, "password", "Patient@12345"));
    }
}
