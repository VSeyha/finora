package com.finora.recurring;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecurringRuleRepository extends JpaRepository<RecurringRule, UUID> {

    List<RecurringRule> findByUserIdOrderByStatusAscNextExecutionDateAsc(UUID userId);

    List<RecurringRule> findByUserIdAndStatusOrderByNextExecutionDateAsc(UUID userId, RecurringRuleStatus status);

    Optional<RecurringRule> findByIdAndUserId(UUID id, UUID userId);

    List<RecurringRule> findByStatusAndNextExecutionDateLessThanEqual(RecurringRuleStatus status, LocalDate date);

    List<RecurringRule> findByStatusAndReminderDaysBeforeGreaterThan(RecurringRuleStatus status, short zero);
}
