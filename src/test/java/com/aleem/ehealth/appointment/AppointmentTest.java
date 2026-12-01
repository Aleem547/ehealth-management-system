package com.aleem.ehealth.appointment;

import com.aleem.ehealth.doctor.Doctor;
import com.aleem.ehealth.patient.Gender;
import com.aleem.ehealth.patient.Patient;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AppointmentTest {

    private final Patient patient =
            new Patient("Ravi", "Kumar", LocalDate.of(1990, 5, 12), Gender.MALE, "9876543210");
    private final Doctor doctor =
            new Doctor("Asha", "Mehta", "Cardiology", "asha@test.com", null);
    private final Instant start = Instant.parse("2026-12-01T04:30:00Z");

    private Appointment newAppointment() {
        return new Appointment(patient, doctor, start, start.plus(Duration.ofMinutes(30)), "Checkup");
    }

    @Test
    void newAppointmentStartsAsScheduled() {
        Appointment appointment = newAppointment();

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.SCHEDULED);
    }

    @Test
    void rejectAndEndTimeBeforeTheStart() {
        assertThatThrownBy(() -> new Appointment(patient, doctor, start, start.minusSeconds(60), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must end after it starts");
    }

    @Test
    void rejectAnAppointmentWithNoLength() {
        assertThatThrownBy(() -> new Appointment(patient, doctor, start, start, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scheduledAppointmentCanBeCancelled() {
        Appointment appointment = newAppointment();

        appointment.cancel();

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.CANCELLED);
    }

    @Test
    void scheduledAppointmentCanBeCompleted() {
        Appointment appointment = newAppointment();

        appointment.complete();

        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.COMPLETED);
    }

    @Test
    void cannotCancelTwice() {
        Appointment appointment = newAppointment();
        appointment.cancel();

        assertThatThrownBy(appointment::cancel)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("this one is CANCELLED");
    }

    @Test
    void cannotCompleteACancelledAppointment() {
        Appointment appointment = newAppointment();
        appointment.cancel();

        assertThatThrownBy(appointment::complete)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cannotCancelACompletedAppointment() {
        Appointment appointment = newAppointment();
        appointment.complete();

        assertThatThrownBy(appointment::cancel)
                .isInstanceOf(IllegalStateException.class);
    }
}