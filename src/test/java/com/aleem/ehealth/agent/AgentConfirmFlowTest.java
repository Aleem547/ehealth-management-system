package com.aleem.ehealth.agent;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import com.aleem.ehealth.account.Role;
import com.aleem.ehealth.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// The whole booking path, without any AI model: the tools are called directly,
// exactly as the model would call them, then the patient confirms through the real API.
class AgentConfirmFlowTest extends IntegrationTestBase {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private AppointmentAgentToolsFactory toolsFactory;

    private ApiClient api;
    private String adminToken;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();
    }

    @Test
    void aProposalBecomesABookingOnlyWhenThePatientConfirms() {
        // Arrange: a doctor with a specialization no other test uses, and a patient
        String specialization = "Agentology " + UUID.randomUUID().toString().substring(0, 8);
        Long doctorId = newDoctor(specialization);
        Response patient = newPatient();
        Long patientId = patient.number("patientId");
        String patientToken = patient.token();
        LocalDate monday = LocalDate.now(INDIA).with(TemporalAdjusters.next(DayOfWeek.MONDAY));

        // The agent's tool calls, for this patient and this message
        AppointmentAgentTools tools = toolsFactory.forPatient(
                new CurrentUser(0L, Role.PATIENT, null, patientId), "Book me on Monday at 10:00");
        tools.searchDoctors(specialization);
        tools.findFreeSlots(doctorId, monday.toString(), null);
        String proposed = tools.proposeBooking(doctorId, monday.toString(), "10:00");

        assertThat(proposed).contains("NOT booked");
        BookingProposal proposal = tools.proposal().orElseThrow();

        // Nothing is booked yet: the proposal only lives in the agent's answer
        assertThat(historyOf(patientId, patientToken)).isEmpty();

        // Act: the patient presses Confirm, which sends the proposal to the normal booking endpoint
        Response confirmed = api.post("/appointments", patientToken, confirmBody(proposal));

        // Assert: booked, and the slot is no longer offered
        assertThat(confirmed.status()).isEqualTo(201);
        assertThat(historyOf(patientId, patientToken)).hasSize(1);
        assertThat(freeStartTimes(doctorId, monday, patientToken)).doesNotContain(proposal.startsAt().toString());

        // Pressing Confirm twice can't double-book: the database refuses the overlap
        assertThat(api.post("/appointments", patientToken, confirmBody(proposal)).status()).isEqualTo(409);
    }

    private static Map<String, Object> confirmBody(BookingProposal proposal) {
        return Map.of(
                "patientId", proposal.patientId(),
                "doctorId", proposal.doctorId(),
                "startsAt", proposal.startsAt().toString(),
                "durationMinutes", proposal.durationMinutes());
    }

    @SuppressWarnings("unchecked")
    private List<Object> historyOf(Long patientId, String token) {
        Response response = api.get("/patients/" + patientId + "/appointments", token);
        assertThat(response.status()).isEqualTo(200);
        return (List<Object>) response.body().get("content");
    }

    @SuppressWarnings("unchecked")
    private List<String> freeStartTimes(Long doctorId, LocalDate date, String token) {
        Response response = api.get("/doctors/" + doctorId + "/free-slots?date=" + date, token);
        assertThat(response.status()).isEqualTo(200);
        return response.items().stream()
                .map(slot -> (String) ((Map<String, Object>) slot).get("startsAt"))
                .toList();
    }

    private Long newDoctor(String specialization) {
        Response created = api.post("/doctors", adminToken, Map.of(
                "firstName", "Test",
                "lastName", "Doctor",
                "specialization", specialization,
                "email", "doctor-" + UUID.randomUUID() + "@test.local",
                "password", "Doctor@12345"));
        assertThat(created.status()).isEqualTo(201);
        return created.number("id");
    }

    private Response newPatient() {
        Map<String, Object> patient = Map.of(
                "firstName", "Test",
                "lastName", "Patient",
                "dateOfBirth", "1995-01-01",
                "gender", "FEMALE",
                "email", "patient-" + UUID.randomUUID() + "@test.local",
                "phone", "9000000000");
        Response registered = api.post("/auth/register", null,
                Map.of("patient", patient, "password", "Patient@12345"));
        assertThat(registered.status()).isEqualTo(201);
        return registered;
    }
}