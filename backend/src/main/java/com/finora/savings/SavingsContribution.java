package com.finora.savings;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "savings_contributions")
public class SavingsContribution {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "savings_goal_id", nullable = false)
    private UUID savingsGoalId;

    @Column(name = "source_account_id", nullable = false)
    private UUID sourceAccountId;

    @Column(name = "amount", precision = 19, scale = 4, nullable = false)
    private BigDecimal amount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "source_currency_code", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String sourceCurrencyCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "goal_currency_code", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String goalCurrencyCode;

    @Column(name = "exchange_rate", precision = 19, scale = 8, nullable = false)
    private BigDecimal exchangeRate = BigDecimal.ONE;

    @Column(name = "converted_amount", precision = 19, scale = 4, nullable = false)
    private BigDecimal convertedAmount;

    @Column(name = "contribution_date", nullable = false)
    private LocalDate contributionDate;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getSavingsGoalId() { return savingsGoalId; }
    public void setSavingsGoalId(UUID savingsGoalId) { this.savingsGoalId = savingsGoalId; }
    public UUID getSourceAccountId() { return sourceAccountId; }
    public void setSourceAccountId(UUID sourceAccountId) { this.sourceAccountId = sourceAccountId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getSourceCurrencyCode() { return sourceCurrencyCode == null ? null : sourceCurrencyCode.trim(); }
    public void setSourceCurrencyCode(String sourceCurrencyCode) { this.sourceCurrencyCode = sourceCurrencyCode; }
    public String getGoalCurrencyCode() { return goalCurrencyCode == null ? null : goalCurrencyCode.trim(); }
    public void setGoalCurrencyCode(String goalCurrencyCode) { this.goalCurrencyCode = goalCurrencyCode; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public BigDecimal getConvertedAmount() { return convertedAmount; }
    public void setConvertedAmount(BigDecimal convertedAmount) { this.convertedAmount = convertedAmount; }
    public LocalDate getContributionDate() { return contributionDate; }
    public void setContributionDate(LocalDate contributionDate) { this.contributionDate = contributionDate; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
