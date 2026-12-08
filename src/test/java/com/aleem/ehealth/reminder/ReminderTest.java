package com.aleem.ehealth.reminder;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("unchecked")
class ReminderTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private ReminderService reminderService;

    private ApiClient api;
    private String adminToken;
    private Long doctorId;
    private String doctorToken;
    private String otherDoctorToken;
    private Long patientId;
    private String patientToken;
    private String otherPatientToken;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();

        String doctorEmail = "doctor-" + UUID.randomUUID() + "@test.local";
        doctorId = newDoctor(doctorEmail);
        doctorToken = api.login(doctorEmail, "Doctor@12345").token();
        String otherEmail = "doctor-" + UUID.randomUUID() + "@test.local";
        newDoctor(otherEmail);
        otherDoctorToken = api.login(otherEmail, "Doctor@12345").token();

        Response patient = newPatient();
        patientId = patient.number("patientId");
        patientToken = patient.token();
        otherPatientToken = newPatient().token();
    }

    @Test
    void aVisitInTheNext24HoursGetsExactlyOneReminder() {
        Long soon = book(Duration.ofHours(3));

        reminderService.createDueReminders();
        reminderService.createDueReminders(); // a second run must not repeat it

        List<Map<String, Object>> mine = remindersFor(soon, patientToken);
        assertThat(mine).hasSize(1);
        assertThat(mine.getFirst().get("kind")).isEqualTo("AUTO");
        assertThat((String) mine.getFirst().get("message")).startsWith("Your visit with Dr. Test Doctor is");
        assertThat(mine.getFirst().get("read")).isEqualTo(false);
    }

    @Test
    void laterAndCancelledVisitsGetNone() {
        Long later = book(Duration.ofDays(3));
        Long cancelled = book(Duration.ofHours(5));
        api.post("/appointments/" + cancelled + "/cancel", patientToken, Map.of());

        reminderService.createDueReminders();

        assertThat(remindersFor(later, patientToken)).isEmpty();
        assertThat(remindersFor(cancelled, patientToken)).isEmpty();
    }

    @Test
    void patientsSeeAndReadOnlyTheirOwnReminders() {
        Long soon = book(Duration.ofHours(2));
        reminderService.createDueReminders();
        Long reminderId = ((Number) remindersFor(soon, patientToken).getFirst().get("id")).longValue();

        // Another patient doesn't see it, and can't mark it read: it looks like it doesn't exist
        assertThat(remindersFor(soon, otherPatientToken)).isEmpty();
        assertThat(api.post("/reminders/" + reminderId + "/read", otherPatientToken, null).status()).isEqualTo(404);

        assertThat(api.post("/reminders/" + reminderId + "/read", patientToken, null).status()).isEqualTo(204);
        assertThat(remindersFor(soon, patientToken).getFirst().get("read")).isEqualTo(true);

        // Doctors and admins have no reminders of their own
        assertThat(api.get("/reminders", doctorToken).status()).isEqualTo(403);
    }

    @Test
    void theVisitsDoctorCanSendAReminderByHand() {
        Long later = book(Duration.ofDays(2));
        String path = "/appointments/" + later + "/reminders";

        assertThat(api.post(path, otherDoctorToken, null).status()).isEqualTo(403);
        assertThat(api.post(path, patientToken, null).status()).isEqualTo(403);

        assertThat(api.post(path, doctorToken, null).status()).isEqualTo(201);
        // Not twice within an hour
        assertThat(api.post(path, doctorToken, null).status()).isEqualTo(409);
        // An admin may send one too, but the hour applies to everyone
        assertThat(api.post(path, adminToken, null).status()).isEqualTo(409);

        List<Map<String, Object>> mine = remindersFor(later, patientToken);
        assertThat(mine).hasSize(1);
        assertThat(mine.getFirst().get("kind")).isEqualTo("MANUAL");
    }

    private List<Map<String, Object>> remindersFor(Long appointmentId, String token) {
        Response response = api.get("/reminders", token);
        assertThat(response.status()).isEqualTo(200);
        return response.items().stream()
                .map(item -> (Map<String, Object>) item)
                .filter(r -> ((Number) r.get("appointmentId")).longValue() == appointmentId)
                .toList();
    }

    // Booking doesn't check clinic hours, so any future time works here
    private Long book(Duration fromNow) {
        Instant startsAt = Instant.now().plus(fromNow).truncatedTo(ChronoUnit.MINUTES);
        Response booked = api.post("/appointments", patientToken, Map.of(
                "patientId", patientId,
                "doctorId", doctorId,
                "startsAt", startsAt.toString(),
                "durationMinutes", 30));
        assertThat(booked.status()).isEqualTo(201);
        return booked.number("id");
    }

    private Long newDoctor(String email) {
        Response created = api.post("/doctors", adminToken, Map.of(
                "firstName", "Test",
                "lastName", "Doctor",
                "specialization", "General Medicine",
                "email", email,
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
        Response registered = api.post("/auth/register", null, Map.of("patient", patient, "password", "Patient@12345"));
        assertThat(registered.status()).isEqualTo(201);
        return registered;
    }
}
