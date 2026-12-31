package com.finora.report;

import com.finora.account.AccountDtos;
import com.finora.budget.BudgetDtos;
import com.finora.savings.SavingsDtos;
import com.finora.transaction.TransactionDtos;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ReportDtos {

    private ReportDtos() {}

    public record CategoryBreakdownItem(
            UUID categoryId,
            String categoryName,
            String categoryColor,
            String amount,
            String percentage,
            long transactionCount
    ) {}

    public record MonthlySeriesPoint(
            String month,
            String label,
            String income,
            String expenses,
            String netCashFlow
    ) {}

    public record DashboardSummaryResponse(
            String baseCurrencyCode,
            String baseCurrencySymbol,
            String currentMonth,
            String netWorth,
            String totalAssets,
            String totalLiabilities,
            String monthlyIncome,
            String monthlyExpenses,
            String monthlyNetCashFlow,
            String savingsRatePercent,
            String incomeChangePercent,
            String expenseChangePercent,
            List<MonthlySeriesPoint> trend,
            List<CategoryBreakdownItem> expenseBreakdown,
            List<AccountDtos.AccountResponse> accounts,
            List<BudgetDtos.BudgetResponse> activeBudgets,
            List<SavingsDtos.GoalResponse> activeSavingsGoals,
            List<TransactionDtos.TransactionResponse> recentTransactions
    ) {}

    public record DashboardExpenseSummaryResponse(
            String period,
            LocalDate fromDate,
            LocalDate toDate,
            String baseCurrencyCode,
            String baseCurrencySymbol,
            String totalExpenses,
            String previousTotalExpenses,
            String expenseChangePercent,
            long transactionCount,
            List<CategoryBreakdownItem> expenseBreakdown
    ) {}

    public record CategoryReportResponse(
            String reportType,
            LocalDate fromDate,
            LocalDate toDate,
            String baseCurrencyCode,
            String baseCurrencySymbol,
            String totalAmount,
            List<CategoryBreakdownItem> categories
    ) {}

    public record MonthlyReportResponse(
            int year,
            int month,
            String baseCurrencyCode,
            String baseCurrencySymbol,
            String income,
            String expenses,
            String netCashFlow,
            String previousIncome,
            String previousExpenses,
            String previousNetCashFlow,
            String incomeChangePercent,
            String expenseChangePercent,
            List<CategoryBreakdownItem> incomeCategories,
            List<CategoryBreakdownItem> expenseCategories
    ) {}

    public record CashFlowReportResponse(
            LocalDate fromDate,
            LocalDate toDate,
            String baseCurrencyCode,
            String baseCurrencySymbol,
            String totalInflow,
            String totalOutflow,
            String netCashFlow,
            List<MonthlySeriesPoint> periods
    ) {}
}
