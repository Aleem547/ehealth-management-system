package com.aleem.ehealth.care;

import com.aleem.ehealth.agent.AgentResponse;
import com.aleem.ehealth.agent.AppointmentAgentService;
import com.aleem.ehealth.agent.AppointmentAgentToolsFactory;
import com.aleem.ehealth.appointment.ClinicHours;
import com.aleem.ehealth.assistant.AskResponse;
import com.aleem.ehealth.assistant.AssistantService;
import com.aleem.ehealth.security.CurrentUser;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// One help chat for patients: the router picks an assistant, and each assistant
// keeps every rule it already had (tools and guards for booking, sources and refusals for questions)
@Service
public class CareService {

    private final CareRouter router;
    private final AppointmentAgentService agentService;
    private final AppointmentAgentToolsFactory toolsFactory;
    private final AssistantService assistantService;
    private final ClinicHours hours;
    private final Clock clock;

    public CareService(CareRouter router,
                       AppointmentAgentService agentService,
                       AppointmentAgentToolsFactory toolsFactory,
                       AssistantService assistantService,
                       ClinicHours hours,
                       Clock clock) {
        this.router = router;
        this.agentService = agentService;
        this.toolsFactory = toolsFactory;
        this.assistantService = assistantService;
        this.hours = hours;
        this.clock = clock;
    }

    public CareResponse handle(CurrentUser user, CareRequest request) {
        LocalDate today = LocalDate.now(clock.withZone(hours.zone()));
        CareRouter.Decision decision = router.route(
                request.message(), request.lastRoute(), request.rescheduleAppointmentId() != null, today);
        String routeStep = "route %s (%s)".formatted(decision.route(), decision.reason());

        if (decision.route() == Route.BOOKING) {
            // The factory refuses anyone but a patient, and checks the visit being moved
            AgentResponse answer = agentService.handle(request.message(), request.historyOrEmpty(),
                    toolsFactory.forPatient(user, request.message(), request.rescheduleAppointmentId()));
            List<String> steps = new ArrayList<>();
            steps.add(routeStep);
            steps.addAll(answer.steps());
            return new CareResponse(Route.BOOKING, answer.reply(), List.of(), false, answer.proposal(), steps);
        }

        AskResponse answer = assistantService.ask(request.message());
        return new CareResponse(Route.QUESTION, answer.answer(), answer.sources(), answer.grounded(),
                null, List.of(routeStep));
    }
}
