package com.finora.group;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "fn_group_expense_audits")
public class GroupExpenseAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "expense_id", nullable = false)
    private UUID expenseId;

    @Column(name = "action", length = 30, nullable = false)
    private String action;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "previous_data", columnDefinition = "jsonb")
    private Map<String, Object> previousData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_data", columnDefinition = "jsonb")
    private Map<String, Object> newData;

    @Column(name = "action_by_user_id", nullable = false)
    private UUID actionByUserId;

    @Column(name = "reason")
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setExpenseId(UUID expenseId) { this.expenseId = expenseId; }
    public void setAction(String action) { this.action = action; }
    public void setPreviousData(Map<String, Object> previousData) { this.previousData = previousData; }
    public void setNewData(Map<String, Object> newData) { this.newData = newData; }
    public void setActionByUserId(UUID actionByUserId) { this.actionByUserId = actionByUserId; }
    public void setReason(String reason) { this.reason = reason; }
}
