package com.aleem.ehealth.reminder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

// Every few minutes: remind patients of visits in the next 24 hours.
// Switched off in tests, which call ReminderService directly at the moment they choose.
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.reminders.enabled", havingValue = "true")
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final ReminderService reminderService;

    public ReminderScheduler(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @Scheduled(fixedDelayString = "${app.reminders.check-every:PT5M}", initialDelayString = "PT30S")
    public void remindUpcomingVisits() {
        try {
            int created = reminderService.createDueReminders();
            if (created > 0) {
                log.info("Created {} appointment reminders", created);
            }
        } catch (RuntimeException e) {
            // A failed run must not stop the next one
            log.warn("Reminder check failed, will try again next time", e);
        }
    }
}
