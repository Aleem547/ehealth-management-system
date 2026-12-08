package com.aleem.ehealth.appointment;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Moving a visit = cancel the old one + book the new one, both or neither
class RescheduleTest extends IntegrationTestBase {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    @Value("${local.server.port}")
    private int port;

    private ApiClient api;
    private String adminToken;
    private Long doctorId;
    private String doctorToken;
    private Long patientId;
    private String patientToken;
    private Long otherPatientId;
    private String otherPatientToken;
    private LocalDate monday;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();
        String doctorEmail = "doctor-" + UUID.randomUUID() + "@test.local";
        doctorId = newDoctor(doctorEmail);
        doctorToken = api.login(doctorEmail, "Doctor@12345").token();
        Response patient = newPatient();
        patientId = patient.number("patientId");
        patientToken = patient.token();
        Response other = newPatient();
        otherPatientId = other.number("patientId");
        otherPatientToken = other.token();
        monday = LocalDate.now(INDIA).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    @Test
    void movingAVisitCancelsTheOldOneAndBooksTheNewOne() {
        Long old = book(patientId, patientToken, at(10, 0));

        Response moved = api.post("/appointments/" + old + "/reschedule", patientToken, move(at(11, 0)));

        assertThat(moved.status()).isEqualTo(200);
        assertThat(moved.body().get("status")).isEqualTo("SCHEDULED");
        assertThat(moved.body().get("startsAt")).isEqualTo(at(11, 0).toString());
        // The reason travels with the visit
        assertThat(moved.body().get("reason")).isEqualTo("Back pain");
        assertThat(status(old)).isEqualTo("CANCELLED");
    }

    @Test
    void aMoveToATakenTimeChangesNothing() {
        Long old = book(patientId, patientToken, at(10, 0));
        book(otherPatientId, otherPatientToken, at(12, 0));

        Response clash = api.post("/appointments/" + old + "/reschedule", patientToken, move(at(12, 0)));

        assertThat(clash.status()).isEqualTo(409);
        // The cancellation was rolled back together with the failed booking
        assertThat(status(old)).isEqualTo("SCHEDULED");
    }

    @Test
    void aVisitCanMoveToAnOverlappingTimeWithTheSameDoctor() {
        Long old = book(patientId, patientToken, at(10, 0));

        // 10:00-10:30 -> 10:15-10:45 overlaps only the visit being moved
        assertThat(api.post("/appointments/" + old + "/reschedule", patientToken, move(at(10, 15))).status())
                .isEqualTo(200);
    }

    @Test
    void onlyThePatientOrAnAdminCanMoveAVisit() {
        Long old = book(patientId, patientToken, at(10, 0));
        String path = "/appointments/" + old + "/reschedule";

        assertThat(api.post(path, otherPatientToken, move(at(11, 0))).status()).isEqualTo(403);
        assertThat(api.post(path, doctorToken, move(at(11, 0))).status()).isEqualTo(403);
        assertThat(status(old)).isEqualTo("SCHEDULED");
    }

    @Test
    void aCancelledVisitCantBeMoved() {
        Long old = book(patientId, patientToken, at(10, 0));
        api.post("/appointments/" + old + "/cancel", patientToken, Map.of());

        assertThat(api.post("/appointments/" + old + "/reschedule", patientToken, move(at(11, 0))).status())
                .isEqualTo(409);
    }

    private Instant at(int hour, int minute) {
        return monday.atTime(LocalTime.of(hour, minute)).atZone(INDIA).toInstant();
    }

    private Map<String, Object> move(Instant startsAt) {
        return Map.of("doctorId", doctorId, "startsAt", startsAt.toString(), "durationMinutes", 30);
    }

    private String status(Long appointmentId) {
        return (String) api.get("/appointments/" + appointmentId, adminToken).body().get("status");
    }

    private Long book(Long forPatient, String token, Instant startsAt) {
        Response booked = api.post("/appointments", token, Map.of(
                "patientId", forPatient,
                "doctorId", doctorId,
                "startsAt", startsAt.toString(),
                "durationMinutes", 30,
                "reason", "Back pain"));
        assertThat(booked.status()).isEqualTo(201);
        return booked.number("id");
    }

    private Long newDoctor(String email) {
        Response created = api.post("/doctors", adminToken, Map.of(
                "firstName", "Test", "lastName", "Doctor", "specialization", "Orthopedics",
                "email", email, "password", "Doctor@12345"));
        assertThat(created.status()).isEqualTo(201);
        return created.number("id");
    }

    private Response newPatient() {
        Map<String, Object> patient = Map.of(
                "firstName", "Test", "lastName", "Patient", "dateOfBirth", "1995-01-01", "gender", "FEMALE",
                "email", "patient-" + UUID.randomUUID() + "@test.local", "phone", "9000000000");
        Response registered = api.post("/auth/register", null, Map.of("patient", patient, "password", "Patient@12345"));
        assertThat(registered.status()).isEqualTo(201);
        return registered;
    }
}
