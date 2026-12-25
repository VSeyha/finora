package com.finora.budget;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface BudgetCategoryRepository extends JpaRepository<BudgetCategory, UUID> {
    List<BudgetCategory> findByBudgetId(UUID budgetId);
    List<BudgetCategory> findByBudgetIdIn(Collection<UUID> budgetIds);
    void deleteByBudgetId(UUID budgetId);
}
