package com.aleem.ehealth.security;

import com.aleem.ehealth.account.Role;
import com.aleem.ehealth.appointment.Appointment;
import com.aleem.ehealth.appointment.AppointmentRepository;
import com.aleem.ehealth.audit.AuditAction;
import com.aleem.ehealth.audit.AuditOutcome;
import com.aleem.ehealth.audit.AuditService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

// Every "is this yours?" rule lives here, in one place.
// Services call it, so the web API and later the AI agent follow the same rules.
@Component
public class AccessGuard {

    private final AppointmentRepository appointments;
    private final AuditService auditService;

    public AccessGuard(AppointmentRepository appointments, AuditService auditService) {
        this.appointments = appointments;
        this.auditService = auditService;
    }

    public CurrentUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            throw new AccessDeniedException("You need to log in");
        }
        Jwt jwt = token.getToken();
        return new CurrentUser(
                Long.valueOf(jwt.getSubject()),
                Role.valueOf(jwt.getClaimAsString("role")),
                longClaim(jwt, "doctorId"),
                longClaim(jwt, "patientId"));
    }

    // Every look at a patient's records is written to the audit log,
    // whether it was allowed or not
    public void requireCanViewPatient(Long patientId, AuditAction action) {
        CurrentUser user = currentUser();
        boolean allowed = user.isAdmin()
                || user.isPatient(patientId)
                // A doctor may see a patient only if that patient has seen them
                || (user.role() == Role.DOCTOR
                    && appointments.existsByDoctorIdAndPatientId(user.doctorId(), patientId));

        auditService.record(user, action, patientId, allowed ? AuditOutcome.ALLOWED : AuditOutcome.DENIED);

        if (!allowed) {
            throw new AccessDeniedException("You can't view this patient's records");
        }
    }

    public void requireCanBookFor(Long patientId) {
        CurrentUser user = currentUser();
        if (!user.isAdmin() && !user.isPatient(patientId)) {
            throw new AccessDeniedException("You can only book appointments for yourself");
        }
    }

    public void requireCanView(Appointment appointment) {
        CurrentUser user = currentUser();
        if (!user.isAdmin() && !isInvolved(user, appointment)) {
            throw new AccessDeniedException("You can't view this appointment");
        }
    }

    public void requireCanCancel(Appointment appointment) {
        CurrentUser user = currentUser();
        if (!user.isAdmin() && !isInvolved(user, appointment)) {
            throw new AccessDeniedException("You can only cancel your own appointments");
        }
    }

    public void requireCanComplete(Appointment appointment) {
        CurrentUser user = currentUser();
        if (!user.isAdmin() && !user.isDoctor(appointment.getDoctor().getId())) {
            throw new AccessDeniedException("Only the appointment's doctor can mark it as completed");
        }
    }

    // Medical notes are written only by the doctor who saw the patient: not even an admin
    public void requireCanWriteRecord(Appointment appointment) {
        CurrentUser user = currentUser();
        if (!user.isDoctor(appointment.getDoctor().getId())) {
            throw new AccessDeniedException("Only the appointment's doctor can write its medical record");
        }
    }

    // A reminder can come from the visit's own doctor, or from an admin
    public void requireCanRemind(Appointment appointment) {
        CurrentUser user = currentUser();
        if (!user.isAdmin() && !user.isDoctor(appointment.getDoctor().getId())) {
            throw new AccessDeniedException("Only the appointment's doctor or an admin can send a reminder");
        }
    }

    public void requireCanViewSchedule(Long doctorId) {
        CurrentUser user = currentUser();
        if (!user.isAdmin() && !user.isDoctor(doctorId)) {
            throw new AccessDeniedException("You can only view your own schedule");
        }
    }

    private boolean isInvolved(CurrentUser user, Appointment appointment) {
        return user.isDoctor(appointment.getDoctor().getId())
                || user.isPatient(appointment.getPatient().getId());
    }

    private static Long longClaim(Jwt jwt, String name) {
        Object value = jwt.getClaim(name);
        return value instanceof Number number ? number.longValue() : null;
    }
}