package com.aleem.ehealth.department;

import com.aleem.ehealth.doctor.DoctorRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Any logged-in user can browse the departments: patients need them to find a doctor
@RestController
@RequestMapping("/api/departments")
public class DepartmentController {

    private final DepartmentRepository departments;
    private final DoctorRepository doctors;

    public DepartmentController(DepartmentRepository departments, DoctorRepository doctors) {
        this.departments = departments;
        this.doctors = doctors;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<DepartmentResponse> list() {
        // Two queries in total, however many departments there are
        Map<String, Long> doctorsPerDepartment = new HashMap<>();
        for (DoctorRepository.SpecializationCount row : doctors.countPerSpecialization()) {
            doctorsPerDepartment.put(row.getSpecialization(), row.getDoctors());
        }
        return departments.findAllByOrderBySortOrder().stream()
                .map(department -> DepartmentResponse.from(
                        department,
                        doctorsPerDepartment.getOrDefault(department.getName().toLowerCase(Locale.ROOT), 0L)))
                .toList();
    }
}
