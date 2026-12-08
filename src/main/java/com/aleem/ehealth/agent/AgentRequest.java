package com.aleem.ehealth.agent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

// message:                 what the patient just wrote
// history:                 the last few turns of this chat, so "Thursday at 10" is understood.
//                          It comes from the patient's own browser, so it is treated as context only:
//                          every id, date and time is still checked in Java, never taken from it.
// rescheduleAppointmentId: the visit being moved, when the chat was opened from a reminder
public record AgentRequest(
        @NotBlank @Size(max = 500) String message,
        @Size(max = 6) List<@Valid Turn> history,
        Long rescheduleAppointmentId) {

    public record Turn(
            @Pattern(regexp = "PATIENT|ASSISTANT") String speaker,
            @NotBlank @Size(max = 1000) String text) {
    }

    public List<Turn> historyOrEmpty() {
        return history == null ? List.of() : history;
    }
}
