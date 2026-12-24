package com.finora.recurring;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class RecurringDtos {

    private RecurringDtos() {}

    public record CreateRecurringRuleRequest(
            @NotNull(message = "Rule type is required")
            RecurringRuleType type,

            @NotNull(message = "Account is required")
            UUID accountId,

            UUID destinationAccountId,
            UUID categoryId,

            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            BigDecimal amount,

            @Size(max = 500)
            String description,

            @NotNull(message = "Frequency is required")
            RecurringFrequency frequency,

            @Min(1) @Max(31)
            Integer anchorDay,

            @NotNull(message = "Start date is required")
            LocalDate startDate,

            LocalDate endDate,

            @Min(0) @Max(30)
            Integer reminderDaysBefore
    ) {}

    public record UpdateRecurringRuleRequest(
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            BigDecimal amount,

            @Size(max = 500)
            String description,

            LocalDate endDate,

            @Min(0) @Max(30)
            Integer reminderDaysBefore
    ) {}

    public record RecurringRuleResponse(
            UUID id,
            RecurringRuleType type,
            UUID accountId,
            String accountName,
            UUID destinationAccountId,
            String destinationAccountName,
            UUID categoryId,
            String categoryName,
            String amount,
            String currencyCode,
            String currencySymbol,
            String description,
            RecurringFrequency frequency,
            Integer anchorDay,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate nextExecutionDate,
            RecurringRuleStatus status,
            int reminderDaysBefore,
            Instant createdAt
    ) {}

    public record RecurringExecutionResponse(
            UUID id,
            UUID recurringRuleId,
            LocalDate scheduledDate,
            RecurringExecutionStatus status,
            String errorMessage,
            int retryCount,
            Instant executedAt
    ) {
        static RecurringExecutionResponse from(RecurringExecution e) {
            return new RecurringExecutionResponse(
                    e.getId(),
                    e.getRecurringRuleId(),
                    e.getScheduledDate(),
                    e.getStatus(),
                    e.getErrorMessage(),
                    e.getRetryCount(),
                    e.getExecutedAt()
            );
        }
    }
}
