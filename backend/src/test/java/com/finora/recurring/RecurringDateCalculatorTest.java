package com.finora.recurring;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class RecurringDateCalculatorTest {

    private final RecurringDateCalculator calc = new RecurringDateCalculator();

    @Test
    void monthlyPreserves31stAnchorAcrossShortMonthsAndLeapYears() {
        // Non-leap year 2026: Jan 31 -> Feb 28 -> Mar 31 -> Apr 30 -> May 31
        LocalDate d1 = LocalDate.of(2026, 1, 31);
        LocalDate d2 = calc.nextOccurrence(d1, RecurringFrequency.MONTHLY, 31);
        LocalDate d3 = calc.nextOccurrence(d2, RecurringFrequency.MONTHLY, 31);
        LocalDate d4 = calc.nextOccurrence(d3, RecurringFrequency.MONTHLY, 31);
        LocalDate d5 = calc.nextOccurrence(d4, RecurringFrequency.MONTHLY, 31);

        assertThat(d2).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(d3).isEqualTo(LocalDate.of(2026, 3, 31));
        assertThat(d4).isEqualTo(LocalDate.of(2026, 4, 30));
        assertThat(d5).isEqualTo(LocalDate.of(2026, 5, 31));

        // Leap year 2028: Jan 31 -> Feb 29 -> Mar 31
        LocalDate leapFeb = calc.nextOccurrence(LocalDate.of(2028, 1, 31), RecurringFrequency.MONTHLY, 31);
        LocalDate leapMar = calc.nextOccurrence(leapFeb, RecurringFrequency.MONTHLY, 31);
        assertThat(leapFeb).isEqualTo(LocalDate.of(2028, 2, 29));
        assertThat(leapMar).isEqualTo(LocalDate.of(2028, 3, 31));
    }

    @Test
    void handlesDailyWeeklyAndYearlyLeapDay() {
        assertThat(calc.nextOccurrence(LocalDate.of(2026, 12, 24), RecurringFrequency.DAILY, null))
                .isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(calc.nextOccurrence(LocalDate.of(2026, 12, 24), RecurringFrequency.WEEKLY, null))
                .isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(calc.nextOccurrence(LocalDate.of(2028, 2, 29), RecurringFrequency.YEARLY, 29))
                .isEqualTo(LocalDate.of(2029, 2, 28));
    }
}
