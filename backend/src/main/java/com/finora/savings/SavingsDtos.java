package com.finora.savings;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class SavingsDtos {

    private SavingsDtos() {}

    public record CreateGoalRequest(
            @NotBlank(message = "Goal name is required")
            @Size(min = 1, max = 120)
            String name,

            @NotNull(message = "Target amount is required")
            @DecimalMin(value = "0.01", message = "Target amount must be greater than zero")
            BigDecimal targetAmount,

            @NotBlank(message = "Currency code is required")
            @Size(min = 3, max = 3)
            String currencyCode,

            LocalDate deadline,

            @Size(max = 500)
            String description
    ) {}

    public record UpdateGoalRequest(
            @Size(min = 1, max = 120)
            String name,

            @DecimalMin(value = "0.01", message = "Target amount must be greater than zero")
            BigDecimal targetAmount,

            LocalDate deadline,

            @Size(max = 500)
            String description,

            SavingsGoalStatus status
    ) {}

    public record AddContributionRequest(
            @NotNull(message = "Source account is required")
            UUID sourceAccountId,

            @NotNull(message = "Contribution amount is required")
            @DecimalMin(value = "0.01", message = "Contribution amount must be greater than zero")
            BigDecimal amount,

            @DecimalMin(value = "0.00000001")
            BigDecimal exchangeRate,

            @NotNull(message = "Contribution date is required")
            LocalDate contributionDate,

            @Size(max = 500)
            String note
    ) {}

    public record ContributionResponse(
            UUID id,
            UUID sourceAccountId,
            String sourceAccountName,
            String amount,
            String sourceCurrencyCode,
            String convertedAmount,
            String goalCurrencyCode,
            String exchangeRate,
            LocalDate contributionDate,
            String note,
            Instant createdAt
    ) {}

    public record GoalResponse(
            UUID id,
            String name,
            String currencyCode,
            String currencySymbol,
            String targetAmount,
            String currentAmount,
            String remainingAmount,
            String progressPercent,
            LocalDate deadline,
            String description,
            SavingsGoalStatus status,
            Instant completedAt,
            List<ContributionResponse> contributions
    ) {}
}
