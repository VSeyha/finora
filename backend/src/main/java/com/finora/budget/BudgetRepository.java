package com.finora.budget;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    List<Budget> findByUserIdAndArchivedFalseOrderByStartDateDescCreatedAtDesc(UUID userId);

    List<Budget> findByUserIdOrderByArchivedAscStartDateDescCreatedAtDesc(UUID userId);

    List<Budget> findByUserIdAndArchivedFalseAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            UUID userId, LocalDate date1, LocalDate date2
    );

    Optional<Budget> findByIdAndUserId(UUID id, UUID userId);
}
