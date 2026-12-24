package com.finora.recurring;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class RecurringScheduler {

    private static final Logger log = LoggerFactory.getLogger(RecurringScheduler.class);

    private final RecurringService recurringService;

    public RecurringScheduler(RecurringService recurringService) {
        this.recurringService = recurringService;
    }

    @Scheduled(cron = "0 */15 * * * *")
    @SchedulerLock(name = "finora_recurring_executor", lockAtLeastFor = "PT1M", lockAtMostFor = "PT10M")
    public void executeDueRules() {
        int count = recurringService.processAllDueRules(LocalDate.now());
        if (count > 0) {
            log.info("Recurring scheduler processed {} due occurrence(s).", count);
        }
    }

    @Scheduled(cron = "0 0 8 * * *")
    @SchedulerLock(name = "finora_recurring_reminders", lockAtLeastFor = "PT1M", lockAtMostFor = "PT10M")
    public void sendDailyReminders() {
        recurringService.sendUpcomingReminders(LocalDate.now());
    }
}
