package com.aleem.ehealth.audit;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuditLogTest extends IntegrationTestBase {

    private record Person(Long id, String token) {
    }

    @Value("${local.server.port}")
    private int port;

    // Talks to the database directly, to try what the app itself never would
    @Autowired
    private JdbcTemplate jdbc;

    private ApiClient api;
    private String adminToken;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();
    }

    @Test
    void recordsAllowedAndDeniedLooksAtAPatient() {
        Person priya = newPatient();
        Person snooper = newPatient();

        api.get("/patients/" + priya.id(), priya.token());       // allowed: her own record
        api.get("/patients/" + priya.id(), snooper.token());     // denied: someone else's

        List<Map<String, Object>> entries = auditEntriesFor(priya.id());

        assertThat(entries).hasSize(2);
        // Newest first: the denied attempt, then Priya's own view
        assertThat(entries.get(0).get("outcome")).isEqualTo("DENIED");
        assertThat(entries.get(0).get("role")).isEqualTo("PATIENT");
        assertThat(entries.get(1).get("outcome")).isEqualTo("ALLOWED");
        assertThat(entries.get(1).get("action")).isEqualTo("VIEW_PATIENT_PROFILE");
    }

    @Test
    void onlyAdminsCanReadTheLog() {
        Person priya = newPatient();

        assertThat(api.get("/audit", priya.token()).status()).isEqualTo(403);
        assertThat(api.get("/audit", adminToken).status()).isEqualTo(200);
    }

    @Test
    void theDatabaseRefusesToChangeOrDeleteEntries() {
        Person priya = newPatient();
        api.get("/patients/" + priya.id(), priya.token());

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE audit_log SET outcome = 'ALLOWED' WHERE patient_id = ?", priya.id()))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("append-only");

        assertThatThrownBy(() -> jdbc.update("DELETE FROM audit_log WHERE patient_id = ?", priya.id()))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("append-only");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> auditEntriesFor(Long patientId) {
        Response response = api.get("/audit?patientId=" + patientId, adminToken);
        assertThat(response.status()).isEqualTo(200);
        return (List<Map<String, Object>>) response.body().get("content");
    }

    private Person newPatient() {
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
        return new Person(registered.number("patientId"), registered.token());
    }
}