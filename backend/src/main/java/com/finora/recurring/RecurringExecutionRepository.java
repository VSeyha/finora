package com.finora.recurring;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecurringExecutionRepository extends JpaRepository<RecurringExecution, UUID> {

    List<RecurringExecution> findByRecurringRuleIdAndUserIdOrderByScheduledDateDescExecutedAtDesc(UUID ruleId, UUID userId);

    Optional<RecurringExecution> findByIdAndRecurringRuleIdAndUserId(UUID id, UUID ruleId, UUID userId);

    boolean existsByRecurringRuleIdAndScheduledDate(UUID ruleId, LocalDate scheduledDate);
}
