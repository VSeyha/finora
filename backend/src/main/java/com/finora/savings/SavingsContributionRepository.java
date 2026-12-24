package com.finora.savings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavingsContributionRepository extends JpaRepository<SavingsContribution, UUID> {
    List<SavingsContribution> findBySavingsGoalIdAndUserIdAndDeletedAtIsNullOrderByContributionDateDescCreatedAtDesc(
            UUID savingsGoalId, UUID userId
    );
    Optional<SavingsContribution> findByIdAndSavingsGoalIdAndUserIdAndDeletedAtIsNull(
            UUID id, UUID savingsGoalId, UUID userId
    );
}
