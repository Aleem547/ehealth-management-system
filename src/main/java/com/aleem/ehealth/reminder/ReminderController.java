package com.aleem.ehealth.reminder;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ReminderController {

    private final ReminderService reminders;

    public ReminderController(ReminderService reminders) {
        this.reminders = reminders;
    }

    @GetMapping("/reminders")
    public List<ReminderResponse> mine() {
        return reminders.mine();
    }

    @PostMapping("/reminders/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@PathVariable Long id) {
        reminders.markRead(id);
    }

    @PostMapping("/appointments/{id}/reminders")
    @ResponseStatus(HttpStatus.CREATED)
    public ReminderResponse send(@PathVariable Long id) {
        return reminders.sendManual(id);
    }
}
