package com.finora.budget;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.UUID;

public interface BudgetAlertLogRepository extends JpaRepository<BudgetAlertLog, UUID> {

    boolean existsByBudgetIdAndBudgetCategoryIdIsNullAndThresholdPercentAndPeriodStart(
            UUID budgetId, short thresholdPercent, LocalDate periodStart
    );

    boolean existsByBudgetIdAndBudgetCategoryIdAndThresholdPercentAndPeriodStart(
            UUID budgetId, UUID budgetCategoryId, short thresholdPercent, LocalDate periodStart
    );
}
