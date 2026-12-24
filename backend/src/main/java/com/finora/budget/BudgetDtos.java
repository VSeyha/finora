package com.finora.budget;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class BudgetDtos {

    private BudgetDtos() {}

    public record CategoryAllocationRequest(
            @NotNull(message = "Category is required")
            UUID categoryId,

            @NotNull(message = "Allocated amount is required")
            @DecimalMin(value = "0.01", message = "Allocated amount must be greater than zero")
            BigDecimal allocatedAmount
    ) {}

    public record CreateBudgetRequest(
            @NotBlank(message = "Budget name is required")
            @Size(min = 1, max = 120)
            String name,

            @NotNull(message = "Budget period is required")
            BudgetPeriodType periodType,

            @NotNull(message = "Start date is required")
            LocalDate startDate,

            @NotNull(message = "End date is required")
            LocalDate endDate,

            @NotNull(message = "Total amount is required")
            @DecimalMin(value = "0.01", message = "Budget amount must be greater than zero")
            BigDecimal totalAmount,

            @Valid
            List<CategoryAllocationRequest> categoryAllocations
    ) {}

    public record UpdateBudgetRequest(
            @Size(min = 1, max = 120)
            String name,

            LocalDate startDate,
            LocalDate endDate,

            @DecimalMin(value = "0.01", message = "Budget amount must be greater than zero")
            BigDecimal totalAmount,

            @Valid
            List<CategoryAllocationRequest> categoryAllocations
    ) {}

    public record CategoryProgressResponse(
            UUID budgetCategoryId,
            UUID categoryId,
            String categoryName,
            String categoryColor,
            String allocatedAmount,
            String spentAmount,
            String remainingAmount,
            String usagePercent
    ) {}

    public record BudgetResponse(
            UUID id,
            String name,
            BudgetPeriodType periodType,
            LocalDate startDate,
            LocalDate endDate,
            String currencyCode,
            String currencySymbol,
            String totalAmount,
            String totalSpent,
            String remainingAmount,
            String usagePercent,
            boolean archived,
            List<CategoryProgressResponse> categories
    ) {}
}
