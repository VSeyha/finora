package com.finora.savings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, UUID> {
    List<SavingsGoal> findByUserIdOrderByStatusAscCreatedAtDesc(UUID userId);
    List<SavingsGoal> findByUserIdAndStatusIn(UUID userId, List<SavingsGoalStatus> statuses);
    Optional<SavingsGoal> findByIdAndUserId(UUID id, UUID userId);
}
