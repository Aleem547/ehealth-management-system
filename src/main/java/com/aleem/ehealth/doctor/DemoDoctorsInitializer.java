package com.aleem.ehealth.doctor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// A fresh database has no doctors, so the demo would have nothing to book.
// On startup this adds one fictional doctor to every department that has none yet.
// Departments that already have doctors are left alone, so running it again changes nothing.
// These doctors have no login: they can be booked, and the admin page adds doctors who log in.
// Switched off in tests (app.demo.seed-doctors=false), which create their own doctors.
@Component
@ConditionalOnProperty(name = "app.demo.seed-doctors", havingValue = "true")
public class DemoDoctorsInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDoctorsInitializer.class);

    // All fictional. example.org addresses can never belong to a real person.
    private static final List<Doctor> DEMO_DOCTORS = List.of(
            new Doctor("Kavita", "Iyer", "General Medicine", "kavita.iyer@dgh.example.org", null),
            new Doctor("Arjun", "Nair", "Pediatrics", "arjun.nair@dgh.example.org", null),
            new Doctor("Vikram", "Rao", "Dermatology", "vikram.rao@dgh.example.org", null),
            new Doctor("Meera", "Joshi", "Dentistry", "meera.joshi@dgh.example.org", null),
            new Doctor("Sameer", "Khan", "ENT", "sameer.khan@dgh.example.org", null),
            new Doctor("Asha", "Mehta", "Cardiology", "asha.mehta@dgh.example.org", null),
            new Doctor("Rahul", "Verma", "Orthopedics", "rahul.verma@dgh.example.org", null),
            new Doctor("Pooja", "Desai", "Gynecology", "pooja.desai@dgh.example.org", null),
            new Doctor("Rohan", "Gupta", "Ophthalmology", "rohan.gupta@dgh.example.org", null),
            new Doctor("Farhan", "Siddiqui", "Neurology", "farhan.siddiqui@dgh.example.org", null),
            new Doctor("Ananya", "Bose", "Psychiatry", "ananya.bose@dgh.example.org", null));

    private final DoctorRepository doctors;

    public DemoDoctorsInitializer(DoctorRepository doctors) {
        this.doctors = doctors;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int added = 0;
        for (Doctor demo : DEMO_DOCTORS) {
            if (!doctors.existsBySpecializationIgnoreCase(demo.getSpecialization())
                    && !doctors.existsByEmail(demo.getEmail())) {
                // A fresh copy each time: the list's objects are templates, never saved themselves
                doctors.save(new Doctor(demo.getFirstName(), demo.getLastName(),
                        demo.getSpecialization(), demo.getEmail(), demo.getPhone()));
                added++;
            }
        }
        if (added > 0) {
            log.info("Added {} demo doctors to departments that had none", added);
        }
    }
}
