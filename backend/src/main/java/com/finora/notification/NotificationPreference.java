package com.finora.notification;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_preferences")
public class NotificationPreference {

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "budget_alerts_enabled", nullable = false)
    private boolean budgetAlertsEnabled = true;

    @Column(name = "recurring_reminders_enabled", nullable = false)
    private boolean recurringRemindersEnabled = true;

    @Column(name = "savings_alerts_enabled", nullable = false)
    private boolean savingsAlertsEnabled = true;

    @Column(name = "email_notifications_enabled", nullable = false)
    private boolean emailNotificationsEnabled = false;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void onTouch() {
        this.updatedAt = Instant.now();
    }

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public boolean isBudgetAlertsEnabled() { return budgetAlertsEnabled; }
    public void setBudgetAlertsEnabled(boolean budgetAlertsEnabled) { this.budgetAlertsEnabled = budgetAlertsEnabled; }
    public boolean isRecurringRemindersEnabled() { return recurringRemindersEnabled; }
    public void setRecurringRemindersEnabled(boolean recurringRemindersEnabled) { this.recurringRemindersEnabled = recurringRemindersEnabled; }
    public boolean isSavingsAlertsEnabled() { return savingsAlertsEnabled; }
    public void setSavingsAlertsEnabled(boolean savingsAlertsEnabled) { this.savingsAlertsEnabled = savingsAlertsEnabled; }
    public boolean isEmailNotificationsEnabled() { return emailNotificationsEnabled; }
    public void setEmailNotificationsEnabled(boolean emailNotificationsEnabled) { this.emailNotificationsEnabled = emailNotificationsEnabled; }
}
