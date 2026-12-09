package com.aleem.ehealth.care;

import com.aleem.ehealth.agent.AgentRequest.Turn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

// message:                 what the patient just wrote
// history:                 the last few turns, for the booking agent (context only)
// lastRoute:               where the previous message went, so "Thursday at 11" stays with the agent
// rescheduleAppointmentId: the visit being moved, when Care was opened from a reminder
public record CareRequest(
        @NotBlank @Size(max = 500) String message,
        @Size(max = 6) List<@Valid Turn> history,
        Route lastRoute,
        Long rescheduleAppointmentId) {

    public List<Turn> historyOrEmpty() {
        return history == null ? List.of() : history;
    }
}
