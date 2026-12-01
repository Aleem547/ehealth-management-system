package com.aleem.ehealth.security;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Every rule from the Phase 2 access table, checked through the real API.
// Each test creates its own doctors and patients with unique emails,
// so tests never depend on each other or on the order they run in.
class AccessRulesTest extends IntegrationTestBase {

    private static final Instant NEXT_WEEK =
            Instant.now().plus(Duration.ofDays(7)).truncatedTo(ChronoUnit.HOURS);

    private record Person(Long id, String token) {
    }

    @Value("${local.server.port}")
    private int port;

    private ApiClient api;
    private String adminToken;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();
    }

    // ---------- logging in ----------

    @Test
    void requestWithoutATokenIsRejected() {
        assertThat(api.get("/doctors", null).status()).isEqualTo(401);
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameAnswer() {
        Response wrongPassword = api.login("admin@test.local", "wrong-password");
        Response unknownEmail = api.login("nobody@test.local", "whatever");

        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(unknownEmail.status()).isEqualTo(401);
        assertThat(wrongPassword.body().get("detail")).isEqualTo(unknownEmail.body().get("detail"));
    }

    @Test
    void forgedTokenIsRejected() {
        assertThat(api.get("/doctors", "this.is.fake").status()).isEqualTo(401);
    }

    // ---------- patients ----------

    @Test
    void patientCanViewTheirOwnProfile() {
        Person priya = newPatient();

        assertThat(api.get("/patients/" + priya.id(), priya.token()).status()).isEqualTo(200);
    }

    @Test
    void patientCannotViewAnotherPatient() {
        Person priya = newPatient();
        Person ravi = newPatient();

        assertThat(api.get("/patients/" + ravi.id(), priya.token()).status()).isEqualTo(403);
    }

    @Test
    void patientCannotListAllPatients() {
        Person priya = newPatient();

        assertThat(api.get("/patients", priya.token()).status()).isEqualTo(403);
    }

    @Test
    void patientCannotAddADoctor() {
        Person priya = newPatient();

        Response response = api.post("/doctors", priya.token(), doctorForm(uniqueEmail("doctor")));

        assertThat(response.status()).isEqualTo(403);
    }

    @Test
    void patientCanBookForThemselvesButNotForOthers() {
        Person priya = newPatient();
        Person ravi = newPatient();
        Person doctor = newDoctor();

        assertThat(book(priya.token(), priya.id(), doctor.id(), NEXT_WEEK).status()).isEqualTo(201);
        assertThat(book(priya.token(), ravi.id(), doctor.id(), NEXT_WEEK.plus(Duration.ofHours(1))).status())
                .isEqualTo(403);
    }

    @Test
    void patientCannotMarkTheirAppointmentCompleted() {
        Person priya = newPatient();
        Person doctor = newDoctor();
        Long appointmentId = book(priya.token(), priya.id(), doctor.id(), NEXT_WEEK).number("id");

        Response response = api.post("/appointments/" + appointmentId + "/complete", priya.token(), null);

        assertThat(response.status()).isEqualTo(403);
    }

    // ---------- doctors ----------

    @Test
    void doctorCanViewTheirOwnPatient() {
        Person priya = newPatient();
        Person doctor = newDoctor();
        book(priya.token(), priya.id(), doctor.id(), NEXT_WEEK);

        assertThat(api.get("/patients/" + priya.id(), doctor.token()).status()).isEqualTo(200);
    }

    @Test
    void doctorCannotViewAPatientTheyHaveNeverSeen() {
        Person stranger = newPatient();
        Person doctor = newDoctor();

        assertThat(api.get("/patients/" + stranger.id(), doctor.token()).status()).isEqualTo(403);
    }

    @Test
    void doctorCanViewOnlyTheirOwnSchedule() {
        Person doctor = newDoctor();
        Person otherDoctor = newDoctor();

        assertThat(api.get(scheduleOf(doctor.id()), doctor.token()).status()).isEqualTo(200);
        assertThat(api.get(scheduleOf(otherDoctor.id()), doctor.token()).status()).isEqualTo(403);
    }

    @Test
    void doctorCannotBookAppointments() {
        Person priya = newPatient();
        Person doctor = newDoctor();

        assertThat(book(doctor.token(), priya.id(), doctor.id(), NEXT_WEEK).status()).isEqualTo(403);
    }

    @Test
    void onlyTheAppointmentsDoctorCanCompleteIt() {
        Person priya = newPatient();
        Person doctor = newDoctor();
        Person otherDoctor = newDoctor();
        Long appointmentId = book(priya.token(), priya.id(), doctor.id(), NEXT_WEEK).number("id");
        String completePath = "/appointments/" + appointmentId + "/complete";

        assertThat(api.post(completePath, otherDoctor.token(), null).status()).isEqualTo(403);

        Response completed = api.post(completePath, doctor.token(), null);
        assertThat(completed.status()).isEqualTo(200);
        assertThat(completed.body().get("status")).isEqualTo("COMPLETED");
    }

    // ---------- booking rules ----------

    @Test
    void overlappingBookingIsRejected() {
        Person priya = newPatient();
        Person ravi = newPatient();
        Person doctor = newDoctor();
        book(priya.token(), priya.id(), doctor.id(), NEXT_WEEK);

        Response clash = book(ravi.token(), ravi.id(), doctor.id(), NEXT_WEEK.plus(Duration.ofMinutes(15)));

        assertThat(clash.status()).isEqualTo(409);
    }

    @Test
    void backToBackBookingIsAllowed() {
        Person priya = newPatient();
        Person ravi = newPatient();
        Person doctor = newDoctor();
        book(priya.token(), priya.id(), doctor.id(), NEXT_WEEK);

        Response next = book(ravi.token(), ravi.id(), doctor.id(), NEXT_WEEK.plus(Duration.ofMinutes(30)));

        assertThat(next.status()).isEqualTo(201);
    }

    // ---------- admin ----------

    @Test
    void adminCanSeeEveryPatient() {
        Person priya = newPatient();

        assertThat(api.get("/patients", adminToken).status()).isEqualTo(200);
        assertThat(api.get("/patients/" + priya.id(), adminToken).status()).isEqualTo(200);
    }

    // ---------- helpers ----------

    private Person newPatient() {
        Map<String, Object> patient = Map.of(
                "firstName", "Test",
                "lastName", "Patient",
                "dateOfBirth", "1995-01-01",
                "gender", "FEMALE",
                "email", uniqueEmail("patient"),
                "phone", "9000000000");
        Response registered = api.post("/auth/register", null,
                Map.of("patient", patient, "password", "Patient@12345"));

        assertThat(registered.status()).isEqualTo(201);
        return new Person(registered.number("patientId"), registered.token());
    }

    private Person newDoctor() {
        String email = uniqueEmail("doctor");
        Response created = api.post("/doctors", adminToken, doctorForm(email));
        assertThat(created.status()).isEqualTo(201);

        Response login = api.login(email, "Doctor@12345");
        return new Person(login.number("doctorId"), login.token());
    }

    private static Map<String, Object> doctorForm(String email) {
        return Map.of(
                "firstName", "Test",
                "lastName", "Doctor",
                "specialization", "General Medicine",
                "email", email,
                "password", "Doctor@12345");
    }

    private Response book(String token, Long patientId, Long doctorId, Instant startsAt) {
        return api.post("/appointments", token, Map.of(
                "patientId", patientId,
                "doctorId", doctorId,
                "startsAt", startsAt.toString(),
                "durationMinutes", 30));
    }

    private static String scheduleOf(Long doctorId) {
        Instant from = NEXT_WEEK.minus(Duration.ofDays(1));
        Instant to = NEXT_WEEK.plus(Duration.ofDays(1));
        return "/doctors/" + doctorId + "/appointments?from=" + from + "&to=" + to;
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@test.local";
    }
}