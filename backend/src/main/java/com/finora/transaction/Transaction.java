package com.finora.transaction;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "transfer_id")
    private UUID transferId;

    @Column(name = "savings_contribution_id")
    private UUID savingsContributionId;

    @Column(name = "recurring_execution_id")
    private UUID recurringExecutionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 24, nullable = false)
    private TransactionType type;

    @Column(name = "amount", precision = 19, scale = 4, nullable = false)
    private BigDecimal amount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency_code", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String currencyCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "base_currency_code", length = 3, nullable = false, columnDefinition = "CHAR(3)")
    private String baseCurrencyCode;

    @Column(name = "exchange_rate_to_base", precision = 19, scale = 8, nullable = false)
    private BigDecimal exchangeRateToBase = BigDecimal.ONE;

    @Column(name = "base_amount", precision = 19, scale = 4, nullable = false)
    private BigDecimal baseAmount;

    @Column(name = "transaction_date", nullable = false)
    private LocalDateTime transactionDate;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public UUID getTransferId() { return transferId; }
    public void setTransferId(UUID transferId) { this.transferId = transferId; }
    public UUID getSavingsContributionId() { return savingsContributionId; }
    public void setSavingsContributionId(UUID savingsContributionId) { this.savingsContributionId = savingsContributionId; }
    public UUID getRecurringExecutionId() { return recurringExecutionId; }
    public void setRecurringExecutionId(UUID recurringExecutionId) { this.recurringExecutionId = recurringExecutionId; }
    public TransactionType getType() { return type; }
    public void setType(TransactionType type) { this.type = type; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrencyCode() { return currencyCode == null ? null : currencyCode.trim(); }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getBaseCurrencyCode() { return baseCurrencyCode == null ? null : baseCurrencyCode.trim(); }
    public void setBaseCurrencyCode(String baseCurrencyCode) { this.baseCurrencyCode = baseCurrencyCode; }
    public BigDecimal getExchangeRateToBase() { return exchangeRateToBase; }
    public void setExchangeRateToBase(BigDecimal exchangeRateToBase) { this.exchangeRateToBase = exchangeRateToBase; }
    public BigDecimal getBaseAmount() { return baseAmount; }
    public void setBaseAmount(BigDecimal baseAmount) { this.baseAmount = baseAmount; }
    public LocalDateTime getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDateTime transactionDate) { this.transactionDate = transactionDate; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
