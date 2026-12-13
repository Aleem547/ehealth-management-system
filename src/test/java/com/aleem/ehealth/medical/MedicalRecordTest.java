package com.aleem.ehealth.medical;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import com.aleem.ehealth.appointment.Appointment;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.doctor.DoctorRepository;
import com.aleem.ehealth.patient.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// Medical records hold the most private data in the system, so every rule gets a test:
// who may write, who may read, write-once, and that every read is audited.
@SuppressWarnings("unchecked")
class MedicalRecordTest extends IntegrationTestBase {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private AppointmentRepository appointments;
    @Autowired
    private PatientRepository patients;
    @Autowired
    private DoctorRepository doctors;

    private ApiClient api;
    private String adminToken;

    // The doctor who sees the patient, another doctor, the patient, and another patient
    private String doctorToken;
    private String otherDoctorToken;
    private Long patientId;
    private String patientToken;
    private String otherPatientToken;
    private Long appointmentId;
    private Long doctorId;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();

        String doctorEmail = "doctor-" + UUID.randomUUID() + "@test.local";
        doctorId = newDoctor(doctorEmail);
        doctorToken = api.login(doctorEmail, "Doctor@12345").token();

        String otherDoctorEmail = "doctor-" + UUID.randomUUID() + "@test.local";
        newDoctor(otherDoctorEmail);
        otherDoctorToken = api.login(otherDoctorEmail, "Doctor@12345").token();

        Response patient = newPatient();
        patientId = patient.number("patientId");
        patientToken = patient.token();
        otherPatientToken = newPatient().token();

        // The API only books future times, so the visit that "already happened" is saved directly
        appointmentId = pastVisit(doctorId);
    }

    @Test
    void theDoctorWritesTheRecordAndThePatientSeesIt() {
        Response written = api.post("/appointments/" + appointmentId + "/record", doctorToken, fullRecord());

        assertThat(written.status()).isEqualTo(201);
        // Writing the record also completes the visit
        assertThat(api.get("/appointments/" + appointmentId, patientToken).body().get("status"))
                .isEqualTo("COMPLETED");

        Response history = api.get("/patients/" + patientId + "/records", patientToken);
        assertThat(history.status()).isEqualTo(200);
        assertThat(history.items()).hasSize(1);

        Map<String, Object> visit = (Map<String, Object>) history.items().getFirst();
        Map<String, Object> record = (Map<String, Object>) visit.get("record");
        assertThat(record.get("diagnosis")).isEqualTo("Viral fever");
        assertThat(record.get("notes")).isEqualTo("Rest and fluids. No warning signs.");

        List<Map<String, Object>> prescriptions = (List<Map<String, Object>>) record.get("prescriptions");
        assertThat(prescriptions).extracting(p -> p.get("medicine")).containsExactly("Paracetamol", "ORS");
        List<Map<String, Object>> labs = (List<Map<String, Object>>) record.get("labResults");
        assertThat(labs).extracting(l -> l.get("testName")).containsExactly("Haemoglobin");
    }

    @Test
    void onlyTheVisitsOwnDoctorCanWriteTheRecord() {
        String path = "/appointments/" + appointmentId + "/record";

        assertThat(api.post(path, otherDoctorToken, fullRecord()).status()).isEqualTo(403);
        assertThat(api.post(path, patientToken, fullRecord()).status()).isEqualTo(403);
        // Not even an admin writes medical notes
        assertThat(api.post(path, adminToken, fullRecord()).status()).isEqualTo(403);
        assertThat(api.post(path, null, fullRecord()).status()).isEqualTo(401);
    }

    @Test
    void aRecordCanBeWrittenOnlyOnce() {
        String path = "/appointments/" + appointmentId + "/record";

        assertThat(api.post(path, doctorToken, fullRecord()).status()).isEqualTo(201);
        assertThat(api.post(path, doctorToken, fullRecord()).status()).isEqualTo(409);
    }

    @Test
    void aVisitCantBeFinishedBeforeItStarts() {
        Long future = book(doctorId);

        assertThat(api.post("/appointments/" + future + "/record", doctorToken, fullRecord()).status())
                .isEqualTo(409);
        assertThat(api.get("/appointments/" + future, patientToken).body().get("status")).isEqualTo("SCHEDULED");
    }

    @Test
    void aLabResultCantBeDatedInTheFuture() {
        String tomorrow = LocalDate.now(INDIA).plusDays(1).toString();
        Map<String, Object> record = Map.of(
                "notes", "Checked bloods.",
                "labResults", List.of(Map.of("testName", "Haemoglobin", "result", "13.2", "takenOn", tomorrow)));

        assertThat(api.post("/appointments/" + appointmentId + "/record", doctorToken, record).status())
                .isEqualTo(400);
        // Nothing was saved, so the visit is still open
        assertThat(api.get("/appointments/" + appointmentId, patientToken).body().get("status"))
                .isEqualTo("SCHEDULED");
    }

    @Test
    void aCancelledVisitCantHaveARecord() {
        api.post("/appointments/" + appointmentId + "/cancel", patientToken, Map.of());

        assertThat(api.post("/appointments/" + appointmentId + "/record", doctorToken, fullRecord()).status())
                .isEqualTo(409);
    }

    @Test
    void onlyThePatientTheirDoctorsAndAdminsCanRead() {
        api.post("/appointments/" + appointmentId + "/record", doctorToken, fullRecord());
        String path = "/patients/" + patientId + "/records";

        assertThat(api.get(path, patientToken).status()).isEqualTo(200);
        assertThat(api.get(path, doctorToken).status()).isEqualTo(200);
        assertThat(api.get(path, adminToken).status()).isEqualTo(200);

        assertThat(api.get(path, otherPatientToken).status()).isEqualTo(403);
        // A doctor this patient has never seen
        assertThat(api.get(path, otherDoctorToken).status()).isEqualTo(403);
        assertThat(api.get(path, null).status()).isEqualTo(401);
    }

    @Test
    void everyReadIsAuditedIncludingBlockedOnes() {
        api.get("/patients/" + patientId + "/records", patientToken);
        api.get("/patients/" + patientId + "/records", otherPatientToken);

        Response audit = api.get("/audit?size=100&patientId=" + patientId, adminToken);
        List<Map<String, Object>> entries = (List<Map<String, Object>>) audit.body().get("content");

        assertThat(entries)
                .filteredOn(e -> e.get("action").equals("VIEW_MEDICAL_RECORDS"))
                .extracting(e -> e.get("outcome"))
                .contains("ALLOWED", "DENIED");
    }

    @Test
    void incompleteRecordsAreRefused() {
        String path = "/appointments/" + appointmentId + "/record";

        // No notes
        assertThat(api.post(path, doctorToken, Map.of("diagnosis", "Viral fever")).status()).isEqualTo(400);
        // A prescription line without a dose
        Map<String, Object> missingDose = Map.of(
                "notes", "Rest",
                "prescriptions", List.of(Map.of("medicine", "Paracetamol", "frequency", "Twice a day", "duration", "5 days")));
        assertThat(api.post(path, doctorToken, missingDose).status()).isEqualTo(400);

        // Nothing was saved, so the visit is still open
        assertThat(api.get("/appointments/" + appointmentId, patientToken).body().get("status"))
                .isEqualTo("SCHEDULED");
    }

    private static Map<String, Object> fullRecord() {
        return Map.of(
                "diagnosis", "Viral fever",
                "notes", "Rest and fluids. No warning signs.",
                "followUp", "Come back if the fever lasts more than 3 days",
                "prescriptions", List.of(
                        Map.of("medicine", "Paracetamol", "dose", "500 mg", "frequency", "Three times a day",
                                "duration", "3 days", "instructions", "After food"),
                        Map.of("medicine", "ORS", "dose", "1 sachet", "frequency", "After each loose motion",
                                "duration", "As needed")),
                "labResults", List.of(
                        Map.of("testName", "Haemoglobin", "result", "13.2", "unit", "g/dL",
                                "referenceRange", "12-15.5", "takenOn", LocalDate.now(INDIA).toString())));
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

    // An hour ago: a visit the doctor has just seen
    private Long pastVisit(Long doctorId) {
        Instant start = Instant.now().minus(Duration.ofHours(1));
        Appointment visit = new Appointment(
                patients.findById(patientId).orElseThrow(),
                doctors.findById(doctorId).orElseThrow(),
                start, start.plus(Duration.ofMinutes(30)), "Fever");
        return appointments.saveAndFlush(visit).getId();
    }

    private Long book(Long doctorId) {
        LocalDate monday = LocalDate.now(INDIA).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        String startsAt = monday.atTime(LocalTime.of(10, 0)).atZone(INDIA).toInstant().toString();
        Response booked = api.post("/appointments", patientToken, Map.of(
                "patientId", patientId,
                "doctorId", doctorId,
                "startsAt", startsAt,
                "durationMinutes", 30));
        assertThat(booked.status()).isEqualTo(201);
        return booked.number("id");
    }
}
