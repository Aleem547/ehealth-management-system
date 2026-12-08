package com.aleem.ehealth.agent;

import com.aleem.ehealth.security.AccessGuard;
import com.aleem.ehealth.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final AccessGuard accessGuard;
    private final AppointmentAgentToolsFactory toolsFactory;
    private final AppointmentAgentService agentService;

    public AgentController(AccessGuard accessGuard,
                           AppointmentAgentToolsFactory toolsFactory,
                           AppointmentAgentService agentService) {
        this.accessGuard = accessGuard;
        this.toolsFactory = toolsFactory;
        this.agentService = agentService;
    }

    // The logged-in user is read here, on the request's own thread, and fixed into
    // the tools before the model runs. Doctors and admins get 403 from the factory.
    @PostMapping("/appointments")
    public AgentResponse chat(@Valid @RequestBody AgentRequest request) {
        CurrentUser user = accessGuard.currentUser();
        AppointmentAgentTools tools =
                toolsFactory.forPatient(user, request.message(), request.rescheduleAppointmentId());
        return agentService.handle(request.message(), request.historyOrEmpty(), tools);
    }
}