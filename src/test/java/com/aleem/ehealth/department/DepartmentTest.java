package com.aleem.ehealth.department;

import com.aleem.ehealth.ApiClient;
import com.aleem.ehealth.ApiClient.Response;
import com.aleem.ehealth.IntegrationTestBase;
import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.doctor.DoctorService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DepartmentTest extends IntegrationTestBase {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private DoctorService doctorService;

    private ApiClient api;
    private String adminToken;

    @BeforeEach
    void setUp() {
        api = new ApiClient(port);
        adminToken = api.login("admin@test.local", "Admin@12345").token();
    }

    @Test
    @SuppressWarnings("unchecked")
    void listsTheElevenDepartmentsInOrderWithTheirKeywords() {
        Response response = api.get("/departments", adminToken);

        assertThat(response.status()).isEqualTo(200);
        List<Map<String, Object>> departments = (List<Map<String, Object>>) (List<?>) response.items();
        assertThat(departments).hasSize(11);
        assertThat(departments.getFirst().get("name")).isEqualTo("General Medicine");
        assertThat(departments.getLast().get("name")).isEqualTo("Psychiatry");

        Map<String, Object> dermatology = departments.stream()
                .filter(d -> d.get("name").equals("Dermatology"))
                .findFirst()
                .orElseThrow();
        assertThat((List<String>) dermatology.get("keywords")).contains("skin", "hair");
    }

    @Test
    @SuppressWarnings("unchecked")
    void countsTheDoctorsInEachDepartment() {
        newDoctor("Ophthalmology", "Count" + suffix());

        List<Map<String, Object>> departments = (List<Map<String, Object>>) (List<?>) api.get("/departments", adminToken).items();
        Map<String, Object> ophthalmology = departments.stream()
                .filter(d -> d.get("name").equals("Ophthalmology"))
                .findFirst()
                .orElseThrow();

        assertThat(((Number) ophthalmology.get("doctorCount")).longValue()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void anEverydayWordFindsTheRightDoctors() {
        // A unique last name, so other tests' doctors can't push ours out of the top 10
        String lastName = "Eyewitness" + suffix();
        Long doctorId = newDoctor("Ophthalmology", lastName);

        // "eye" is one of Ophthalmology's keywords, in any letter case
        assertThat(doctorService.search("eye")).extracting(Doctor::getId).contains(doctorId);
        assertThat(doctorService.search("EYES")).extracting(Doctor::getId).contains(doctorId);
        // A word that belongs to another department doesn't find this doctor
        assertThat(doctorService.search("tooth")).extracting(Doctor::getId).doesNotContain(doctorId);
    }

    @Test
    void departmentsNeedALogin() {
        assertThat(api.get("/departments", null).status()).isEqualTo(401);
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private Long newDoctor(String specialization, String lastName) {
        Response created = api.post("/doctors", adminToken, Map.of(
                "firstName", "Test",
                "lastName", lastName,
                "specialization", specialization,
                "email", "doctor-" + UUID.randomUUID() + "@test.local",
                "password", "Doctor@12345"));
        assertThat(created.status()).isEqualTo(201);
        return created.number("id");
    }
}
