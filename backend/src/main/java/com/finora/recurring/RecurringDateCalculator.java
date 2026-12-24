package com.finora.recurring;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Deterministic recurring date calculator enforcing BR-16:
 * Monthly/Yearly schedules preserve the original anchor_day across shorter months
 * (e.g., Jan 31 -> Feb 28/29 -> Mar 31 -> Apr 30 -> May 31).
 */
@Component
public class RecurringDateCalculator {

    public LocalDate nextOccurrence(LocalDate currentDate, RecurringFrequency frequency, Integer anchorDay) {
        int effectiveAnchor = (anchorDay != null && anchorDay >= 1 && anchorDay <= 31)
                ? anchorDay
                : currentDate.getDayOfMonth();

        return switch (frequency) {
            case DAILY -> currentDate.plusDays(1);
            case WEEKLY -> currentDate.plusWeeks(1);
            case MONTHLY -> {
                YearMonth nextMonth = YearMonth.from(currentDate).plusMonths(1);
                yield nextMonth.atDay(Math.min(effectiveAnchor, nextMonth.lengthOfMonth()));
            }
            case YEARLY -> {
                YearMonth nextYearMonth = YearMonth.of(currentDate.getYear() + 1, currentDate.getMonth());
                yield nextYearMonth.atDay(Math.min(effectiveAnchor, nextYearMonth.lengthOfMonth()));
            }
        };
    }
}
