package com.aleem.ehealth.appointment;

import java.time.Instant;
import java.time.LocalTime;

// startsAt/endsAt are exact moments (UTC); localTime is the clinic's wall-clock time,
// e.g. 10:00, which is what a patient or the agent talks about
public record FreeSlot(Instant startsAt, Instant endsAt, LocalTime localTime) {
}