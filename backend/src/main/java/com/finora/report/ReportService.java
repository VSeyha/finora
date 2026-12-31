package com.finora.report;

import com.finora.account.AccountDtos;
import com.finora.account.AccountService;
import com.finora.budget.BudgetDtos;
import com.finora.budget.BudgetService;
import com.finora.category.Category;
import com.finora.category.CategoryRepository;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import com.finora.savings.SavingsDtos;
import com.finora.savings.SavingsService;
import com.finora.transaction.Transaction;
import com.finora.transaction.TransactionDtos;
import com.finora.transaction.TransactionRepository;
import com.finora.transaction.TransactionService;
import com.finora.transaction.TransactionType;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;
    private final UserRepository userRepository;
    private final AccountService accountService;
    private final BudgetService budgetService;
    private final SavingsService savingsService;
    private final TransactionService transactionService;

    public ReportService(
            TransactionRepository transactionRepository,
            CategoryRepository categoryRepository,
            CurrencyRepository currencyRepository,
            UserRepository userRepository,
            AccountService accountService,
            BudgetService budgetService,
            SavingsService savingsService,
            TransactionService transactionService
    ) {
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRepository = currencyRepository;
        this.userRepository = userRepository;
        this.accountService = accountService;
        this.budgetService = budgetService;
        this.savingsService = savingsService;
        this.transactionService = transactionService;
    }

    @Transactional(readOnly = true)
    public ReportDtos.DashboardSummaryResponse getDashboardSummary(UUID userId, int monthsCount) {
        int safeMonths = Math.min(Math.max(monthsCount, 3), 12);
        CurrencyMeta base = resolveUserBaseCurrency(userId);

        YearMonth currentYm = YearMonth.now();
        YearMonth prevYm = currentYm.minusMonths(1);
        YearMonth trendStart = currentYm.minusMonths(safeMonths - 1L);

        MonthlySeriesResult seriesResult = buildMonthlySeriesWithTotals(
                userId, trendStart.atDay(1), currentYm.atEndOfMonth(), base.digits()
        );
        PeriodTotals curr = seriesResult.totalsByMonth().getOrDefault(currentYm, new PeriodTotals(BigDecimal.ZERO, BigDecimal.ZERO));
        PeriodTotals prev = seriesResult.totalsByMonth().getOrDefault(prevYm, new PeriodTotals(BigDecimal.ZERO, BigDecimal.ZERO));

        BigDecimal netCashFlow = curr.income().subtract(curr.expenses());
        BigDecimal savingsRate = curr.income().signum() > 0
                ? netCashFlow.multiply(HUNDRED).divide(curr.income(), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        List<ReportDtos.MonthlySeriesPoint> trend = seriesResult.points();
        List<ReportDtos.CategoryBreakdownItem> expenseBreakdown = buildCategoryBreakdown(
                userId, TransactionType.EXPENSE, currentYm.atDay(1), currentYm.atEndOfMonth(), base.digits()
        );

        AccountDtos.AccountsOverviewResponse accountsOverview = accountService.listAccounts(userId, false);
        List<BudgetDtos.BudgetResponse> activeBudgets = budgetService.listBudgets(userId, false);
        List<SavingsDtos.GoalResponse> savingsGoals = savingsService.listGoals(userId);
        List<TransactionDtos.TransactionResponse> recentTxs = transactionService
                .listTransactions(userId, null, 0, 5)
                .content();

        return new ReportDtos.DashboardSummaryResponse(
                base.code(),
                base.symbol(),
                currentYm.toString(),
                accountsOverview.netWorth(),
                accountsOverview.totalAssets(),
                accountsOverview.totalLiabilities(),
                MoneyMath.formatAmount(curr.income(), base.digits()),
                MoneyMath.formatAmount(curr.expenses(), base.digits()),
                MoneyMath.formatAmount(netCashFlow, base.digits()),
                savingsRate.toPlainString(),
                percentChange(curr.income(), prev.income()),
                percentChange(curr.expenses(), prev.expenses()),
                trend,
                expenseBreakdown,
                accountsOverview.accounts(),
                activeBudgets,
                savingsGoals,
                recentTxs
        );
    }

    @Transactional(readOnly = true)
    public ReportDtos.DashboardExpenseSummaryResponse getDashboardExpenses(
            UUID userId,
            String period,
            LocalDate referenceDate
    ) {
        String normalizedPeriod = period == null || period.isBlank()
                ? "MONTH"
                : period.trim().toUpperCase(Locale.ROOT);
        LocalDate ref = referenceDate != null ? referenceDate : LocalDate.now();

        LocalDate fromDate;
        LocalDate toDate;
        LocalDate prevFromDate;
        LocalDate prevToDate;

        switch (normalizedPeriod) {
            case "DAY" -> {
                fromDate = ref;
                toDate = ref;
                prevFromDate = ref.minusDays(1);
                prevToDate = ref.minusDays(1);
            }
            case "WEEK" -> {
                fromDate = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                toDate = ref.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
                prevFromDate = fromDate.minusWeeks(1);
                prevToDate = toDate.minusWeeks(1);
            }
            case "MONTH" -> {
                YearMonth ym = YearMonth.from(ref);
                YearMonth prevYm = ym.minusMonths(1);
                fromDate = ym.atDay(1);
                toDate = ym.atEndOfMonth();
                prevFromDate = prevYm.atDay(1);
                prevToDate = prevYm.atEndOfMonth();
            }
            case "YEAR" -> {
                fromDate = LocalDate.of(ref.getYear(), 1, 1);
                toDate = LocalDate.of(ref.getYear(), 12, 31);
                prevFromDate = LocalDate.of(ref.getYear() - 1, 1, 1);
                prevToDate = LocalDate.of(ref.getYear() - 1, 12, 31);
            }
            default -> throw FinoraException.badRequest(
                    "invalid-expense-period",
                    "Period must be one of DAY, WEEK, MONTH, YEAR."
            );
        }

        CurrencyMeta base = resolveUserBaseCurrency(userId);
        BigDecimal currentTotal = transactionRepository.sumTotalExpensesInPeriod(
                userId, fromDate.atStartOfDay(), toDate.plusDays(1).atStartOfDay());
        BigDecimal previousTotal = transactionRepository.sumTotalExpensesInPeriod(
                userId, prevFromDate.atStartOfDay(), prevToDate.plusDays(1).atStartOfDay());

        currentTotal = currentTotal != null ? currentTotal : BigDecimal.ZERO;
        previousTotal = previousTotal != null ? previousTotal : BigDecimal.ZERO;

        List<ReportDtos.CategoryBreakdownItem> expenseBreakdown = buildCategoryBreakdown(
                userId, TransactionType.EXPENSE, fromDate, toDate, base.digits()
        );
        long transactionCount = expenseBreakdown.stream()
                .mapToLong(ReportDtos.CategoryBreakdownItem::transactionCount)
                .sum();

        return new ReportDtos.DashboardExpenseSummaryResponse(
                normalizedPeriod,
                fromDate,
                toDate,
                base.code(),
                base.symbol(),
                MoneyMath.formatAmount(currentTotal, base.digits()),
                MoneyMath.formatAmount(previousTotal, base.digits()),
                percentChange(currentTotal, previousTotal),
                transactionCount,
                expenseBreakdown
        );
    }

    @Transactional(readOnly = true)
    public ReportDtos.MonthlyReportResponse getMonthlyReport(UUID userId, int year, int month, boolean comparePrevious) {
        CurrencyMeta base = resolveUserBaseCurrency(userId);
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        PeriodTotals curr = loadIncomeExpenseTotals(userId, start, end);
        PeriodTotals prev = comparePrevious
                ? loadIncomeExpenseTotals(userId, ym.minusMonths(1).atDay(1), ym.minusMonths(1).atEndOfMonth())
                : new PeriodTotals(BigDecimal.ZERO, BigDecimal.ZERO);

        List<ReportDtos.CategoryBreakdownItem> incomeCats = buildCategoryBreakdown(userId, TransactionType.INCOME, start, end, base.digits());
        List<ReportDtos.CategoryBreakdownItem> expenseCats = buildCategoryBreakdown(userId, TransactionType.EXPENSE, start, end, base.digits());

        return new ReportDtos.MonthlyReportResponse(
                year,
                month,
                base.code(),
                base.symbol(),
                MoneyMath.formatAmount(curr.income(), base.digits()),
                MoneyMath.formatAmount(curr.expenses(), base.digits()),
                MoneyMath.formatAmount(curr.income().subtract(curr.expenses()), base.digits()),
                MoneyMath.formatAmount(prev.income(), base.digits()),
                MoneyMath.formatAmount(prev.expenses(), base.digits()),
                MoneyMath.formatAmount(prev.income().subtract(prev.expenses()), base.digits()),
                percentChange(curr.income(), prev.income()),
                percentChange(curr.expenses(), prev.expenses()),
                incomeCats,
                expenseCats
        );
    }

    @Transactional(readOnly = true)
    public ReportDtos.CategoryReportResponse getCategoryReport(
            UUID userId,
            TransactionType type,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        validateRange(fromDate, toDate);
        CurrencyMeta base = resolveUserBaseCurrency(userId);
        List<ReportDtos.CategoryBreakdownItem> items = buildCategoryBreakdown(userId, type, fromDate, toDate, base.digits());
        BigDecimal total = items.stream()
                .map(i -> new BigDecimal(i.amount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new ReportDtos.CategoryReportResponse(
                type.name(),
                fromDate,
                toDate,
                base.code(),
                base.symbol(),
                MoneyMath.formatAmount(total, base.digits()),
                items
        );
    }

    @Transactional(readOnly = true)
    public ReportDtos.CashFlowReportResponse getCashFlowReport(UUID userId, LocalDate fromDate, LocalDate toDate) {
        validateRange(fromDate, toDate);
        CurrencyMeta base = resolveUserBaseCurrency(userId);
        // FR-10-004: Transfers are excluded from Income & Expense cash flow totals
        PeriodTotals totals = loadIncomeExpenseTotals(userId, fromDate, toDate);
        List<ReportDtos.MonthlySeriesPoint> periods = buildMonthlySeries(userId, fromDate, toDate, base.digits());

        return new ReportDtos.CashFlowReportResponse(
                fromDate,
                toDate,
                base.code(),
                base.symbol(),
                MoneyMath.formatAmount(totals.income(), base.digits()),
                MoneyMath.formatAmount(totals.expenses(), base.digits()),
                MoneyMath.formatAmount(totals.income().subtract(totals.expenses()), base.digits()),
                periods
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(UUID userId, String reportType, LocalDate fromDate, LocalDate toDate) {
        validateRange(fromDate, toDate);
        CurrencyMeta base = resolveUserBaseCurrency(userId);
        Map<UUID, Category> categories = categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)
                .stream().collect(Collectors.toMap(Category::getId, Function.identity()));
        List<Transaction> txs = transactionRepository
                .findInPeriodOrdered(userId, fromDate.atStartOfDay(), toDate.plusDays(1).atStartOfDay());

        StringBuilder sb = new StringBuilder("\uFEFF"); // UTF-8 BOM for Excel compatibility
        sb.append("DateTime,Type,Category,Description,Original Amount,Currency,FX Rate,Base Amount,Base Currency\n");
        var dtFmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        for (Transaction tx : txs) {
            if ("INCOME".equalsIgnoreCase(reportType) && tx.getType() != TransactionType.INCOME) continue;
            if ("EXPENSES".equalsIgnoreCase(reportType) && tx.getType() != TransactionType.EXPENSE) continue;
            if ("CASH_FLOW".equalsIgnoreCase(reportType)
                    && tx.getType() != TransactionType.INCOME && tx.getType() != TransactionType.EXPENSE) continue;

            String catName = tx.getCategoryId() != null && categories.containsKey(tx.getCategoryId())
                    ? categories.get(tx.getCategoryId()).getName()
                    : "";
            sb.append(tx.getTransactionDate().format(dtFmt)).append(',')
                    .append(tx.getType().name()).append(',')
                    .append(csvEscape(catName)).append(',')
                    .append(csvEscape(tx.getDescription() != null ? tx.getDescription() : "")).append(',')
                    .append(MoneyMath.formatAmount(tx.getAmount(), base.digits())).append(',')
                    .append(tx.getCurrencyCode()).append(',')
                    .append(tx.getExchangeRateToBase().toPlainString()).append(',')
                    .append(MoneyMath.formatAmount(tx.getBaseAmount(), base.digits())).append(',')
                    .append(tx.getBaseCurrencyCode()).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(UUID userId, String reportType, LocalDate fromDate, LocalDate toDate) {
        validateRange(fromDate, toDate);
        CurrencyMeta base = resolveUserBaseCurrency(userId);
        ReportDtos.CashFlowReportResponse cf = getCashFlowReport(userId, fromDate, toDate);
        List<ReportDtos.CategoryBreakdownItem> expCats = buildCategoryBreakdown(userId, TransactionType.EXPENSE, fromDate, toDate, base.digits());
        List<ReportDtos.CategoryBreakdownItem> incCats = buildCategoryBreakdown(userId, TransactionType.INCOME, fromDate, toDate, base.digits());

        List<String> lines = new ArrayList<>();
        lines.add("SUMMARY (" + base.code() + " - Transfers excluded from Income/Expense)");
        lines.add(String.format("  Total Income:     %s %s", cf.totalInflow(), base.code()));
        lines.add(String.format("  Total Expenses:   %s %s", cf.totalOutflow(), base.code()));
        lines.add(String.format("  Net Cash Flow:    %s %s", cf.netCashFlow(), base.code()));
        lines.add("");

        if (!"EXPENSES".equalsIgnoreCase(reportType)) {
            lines.add("INCOME BY CATEGORY");
            if (incCats.isEmpty()) {
                lines.add("  (No income recorded in this period)");
            } else {
                for (var c : incCats) {
                    lines.add(String.format("  %-30s %14s %s (%5s%%) [%d tx]",
                            c.categoryName(), c.amount(), base.code(), c.percentage(), c.transactionCount()));
                }
            }
            lines.add("");
        }

        if (!"INCOME".equalsIgnoreCase(reportType)) {
            lines.add("EXPENSES BY CATEGORY");
            if (expCats.isEmpty()) {
                lines.add("  (No expenses recorded in this period)");
            } else {
                for (var c : expCats) {
                    lines.add(String.format("  %-30s %14s %s (%5s%%) [%d tx]",
                            c.categoryName(), c.amount(), base.code(), c.percentage(), c.transactionCount()));
                }
            }
            lines.add("");
        }

        lines.add("MONTHLY CASH FLOW");
        lines.add(String.format("  %-10s %14s %14s %14s", "Month", "Income", "Expenses", "Net"));
        for (var p : cf.periods()) {
            lines.add(String.format("  %-10s %14s %14s %14s", p.month(), p.income(), p.expenses(), p.netCashFlow()));
        }

        String title = "FINORA FINANCIAL REPORT - " + reportType.toUpperCase();
        String subtitle = "Period: " + fromDate + " to " + toDate + " | Reporting Currency: " + base.code();
        return SimplePdfBuilder.buildReport(title, subtitle, lines);
    }

    private PeriodTotals loadIncomeExpenseTotals(UUID userId, LocalDate start, LocalDate end) {
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        for (Object[] row : transactionRepository.sumIncomeAndExpenseInPeriod(
                userId, start.atStartOfDay(), end.plusDays(1).atStartOfDay())) {
            if (row[0] instanceof TransactionType type && row[1] instanceof BigDecimal sum) {
                if (type == TransactionType.INCOME) income = sum;
                else if (type == TransactionType.EXPENSE) expenses = sum;
            }
        }
        return new PeriodTotals(income, expenses);
    }

    private List<ReportDtos.MonthlySeriesPoint> buildMonthlySeries(UUID userId, LocalDate start, LocalDate end, int digits) {
        return buildMonthlySeriesWithTotals(userId, start, end, digits).points();
    }

    private MonthlySeriesResult buildMonthlySeriesWithTotals(UUID userId, LocalDate start, LocalDate end, int digits) {
        List<Object[]> rows = transactionRepository.sumMonthlyIncomeAndExpenseInPeriod(
                userId, start.atStartOfDay(), end.plusDays(1).atStartOfDay());

        Map<YearMonth, BigDecimal> incomeByMonth = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> expenseByMonth = new LinkedHashMap<>();

        YearMonth cursor = YearMonth.from(start);
        YearMonth endYm = YearMonth.from(end);
        while (!cursor.isAfter(endYm)) {
            incomeByMonth.put(cursor, BigDecimal.ZERO);
            expenseByMonth.put(cursor, BigDecimal.ZERO);
            cursor = cursor.plusMonths(1);
        }

        for (Object[] row : rows) {
            if (row[0] instanceof Number yearNum
                    && row[1] instanceof Number monthNum
                    && row[2] instanceof TransactionType type
                    && row[3] instanceof BigDecimal sum) {
                YearMonth ym = YearMonth.of(yearNum.intValue(), monthNum.intValue());
                if (type == TransactionType.INCOME) {
                    incomeByMonth.merge(ym, sum, BigDecimal::add);
                } else if (type == TransactionType.EXPENSE) {
                    expenseByMonth.merge(ym, sum, BigDecimal::add);
                }
            }
        }

        Map<YearMonth, PeriodTotals> totalsByMonth = new LinkedHashMap<>();
        List<ReportDtos.MonthlySeriesPoint> points = new ArrayList<>(incomeByMonth.size());
        for (YearMonth ym : incomeByMonth.keySet()) {
            BigDecimal inc = incomeByMonth.get(ym);
            BigDecimal exp = expenseByMonth.get(ym);
            totalsByMonth.put(ym, new PeriodTotals(inc, exp));
            String label = ym.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + (ym.getYear() % 100);
            points.add(new ReportDtos.MonthlySeriesPoint(
                    ym.toString(),
                    label,
                    MoneyMath.formatAmount(inc, digits),
                    MoneyMath.formatAmount(exp, digits),
                    MoneyMath.formatAmount(inc.subtract(exp), digits)
            ));
        }
        return new MonthlySeriesResult(points, totalsByMonth);
    }

    private List<ReportDtos.CategoryBreakdownItem> buildCategoryBreakdown(
            UUID userId,
            TransactionType type,
            LocalDate start,
            LocalDate end,
            int digits
    ) {
        List<Object[]> rows = transactionRepository.sumByCategoryAndTypeInPeriod(
                userId, type, start.atStartOfDay(), end.plusDays(1).atStartOfDay());
        Map<UUID, Category> categories = categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)
                .stream().collect(Collectors.toMap(Category::getId, Function.identity()));

        BigDecimal total = rows.stream()
                .map(r -> (BigDecimal) r[1])
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<ReportDtos.CategoryBreakdownItem> items = new ArrayList<>();
        for (Object[] row : rows) {
            UUID catId = (UUID) row[0];
            BigDecimal amt = (BigDecimal) row[1];
            long count = ((Number) row[2]).longValue();
            Category cat = catId != null ? categories.get(catId) : null;

            BigDecimal pct = total.signum() > 0
                    ? amt.multiply(HUNDRED).divide(total, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

            items.add(new ReportDtos.CategoryBreakdownItem(
                    catId,
                    cat != null ? cat.getName() : "Uncategorized",
                    cat != null ? cat.getColor() : "#94A3B8",
                    MoneyMath.formatAmount(amt, digits),
                    pct.toPlainString(),
                    count
            ));
        }
        return items;
    }

    private CurrencyMeta resolveUserBaseCurrency(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        String code = user.getBaseCurrencyCode();
        Currency curr = currencyRepository.findById(code).orElse(null);
        return new CurrencyMeta(
                code,
                curr != null ? curr.getSymbol() : "$",
                curr != null ? curr.getMinorUnitDigits() : 2
        );
    }

    private String percentChange(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.signum() == 0) {
            return current.signum() > 0 ? "100.0" : "0.0";
        }
        return current.subtract(previous)
                .multiply(HUNDRED)
                .divide(previous, 1, RoundingMode.HALF_UP)
                .toPlainString();
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw FinoraException.badRequest("invalid-date-range", "End date must be on or after start date.");
        }
    }

    private String csvEscape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private record PeriodTotals(BigDecimal income, BigDecimal expenses) {}
    private record MonthlySeriesResult(List<ReportDtos.MonthlySeriesPoint> points, Map<YearMonth, PeriodTotals> totalsByMonth) {}
    private record CurrencyMeta(String code, String symbol, int digits) {}
}
