package com.finora.budget;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "budget_alert_logs")
public class BudgetAlertLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "budget_id", nullable = false)
    private UUID budgetId;

    @Column(name = "budget_category_id")
    private UUID budgetCategoryId;

    @Column(name = "threshold_percent", nullable = false)
    private short thresholdPercent;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "triggered_at", nullable = false, updatable = false)
    private Instant triggeredAt;

    @PrePersist
    void onCreate() {
        this.triggeredAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public void setBudgetId(UUID budgetId) { this.budgetId = budgetId; }
    public void setBudgetCategoryId(UUID budgetCategoryId) { this.budgetCategoryId = budgetCategoryId; }
    public void setThresholdPercent(short thresholdPercent) { this.thresholdPercent = thresholdPercent; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
    public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }
}
