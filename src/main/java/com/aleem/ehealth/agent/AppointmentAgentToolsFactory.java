package com.aleem.ehealth.agent;

import com.aleem.ehealth.account.Role;
import com.aleem.ehealth.appointment.Appointment;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.appointment.AppointmentStatus;
import com.aleem.ehealth.appointment.AvailabilityService;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.audit.AuditService;
import com.aleem.ehealth.common.ConflictException;
import com.aleem.ehealth.common.NotFoundException;
import com.aleem.ehealth.doctor.DoctorService;
import com.aleem.ehealth.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.time.Clock;

// Builds a fresh set of tools for each request, bound to the logged-in patient
// and to the message they wrote
@Component
public class AppointmentAgentToolsFactory {

    private final DoctorService doctorService;
    private final AvailabilityService availabilityService;
    private final AppointmentRepository appointments;
    private final AuditService auditService;
    private final ClinicHours hours;
    private final Clock clock;

    public AppointmentAgentToolsFactory(DoctorService doctorService,
                                        AvailabilityService availabilityService,
                                        AppointmentRepository appointments,
                                        AuditService auditService,
                                        ClinicHours hours,
                                        Clock clock) {
        this.doctorService = doctorService;
        this.availabilityService = availabilityService;
        this.appointments = appointments;
        this.auditService = auditService;
        this.hours = hours;
        this.clock = clock;
    }

    public AppointmentAgentTools forPatient(CurrentUser user, String message) {
        return forPatient(user, message, null);
    }

    // rescheduleAppointmentId: the visit being moved, or null. It must be the patient's own,
    // still scheduled and still ahead; anything else is refused before the model runs.
    public AppointmentAgentTools forPatient(CurrentUser user, String message, Long rescheduleAppointmentId) {
        if (user.role() != Role.PATIENT || user.patientId() == null) {
            throw new AccessDeniedException("Only patients can use the appointment agent");
        }
        Appointment replacing = null;
        if (rescheduleAppointmentId != null) {
            replacing = appointments.findWithPeopleById(rescheduleAppointmentId)
                    // Someone else's visit looks exactly like a missing one
                    .filter(visit -> visit.getPatient().getId().equals(user.patientId()))
                    .orElseThrow(() -> new NotFoundException("Appointment " + rescheduleAppointmentId + " not found"));
            if (replacing.getStatus() != AppointmentStatus.SCHEDULED || !replacing.getStartsAt().isAfter(clock.instant())) {
                throw new ConflictException("That visit can't be moved any more");
            }
        }
        return new AppointmentAgentTools(user, message, doctorService, availabilityService,
                appointments, auditService, hours, clock, replacing);
    }
}