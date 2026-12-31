package com.finora.report;

import com.finora.account.AccountService;
import com.finora.budget.BudgetService;
import com.finora.category.Category;
import com.finora.category.CategoryRepository;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import com.finora.savings.SavingsService;
import com.finora.transaction.Transaction;
import com.finora.transaction.TransactionRepository;
import com.finora.transaction.TransactionService;
import com.finora.transaction.TransactionType;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock private TransactionRepository transactionRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private UserRepository userRepository;
    @Mock private AccountService accountService;
    @Mock private BudgetService budgetService;
    @Mock private SavingsService savingsService;
    @Mock private TransactionService transactionService;

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = new ReportService(
                transactionRepository, categoryRepository, currencyRepository,
                userRepository, accountService, budgetService, savingsService, transactionService
        );
    }

    @Test
    void cashFlowReportExcludesTransfersAndGeneratesValidCsvAndPdf() {
        UUID userId = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 31);

        User user = new User();
        user.setId(userId);
        user.setBaseCurrencyCode("USD");

        Currency usd = mock(Currency.class);
        lenient().when(usd.getSymbol()).thenReturn("$");
        lenient().when(usd.getMinorUnitDigits()).thenReturn((short) 2);

        Transaction salary = new Transaction();
        salary.setType(TransactionType.INCOME);
        salary.setAmount(new BigDecimal("4000.0000"));
        salary.setCurrencyCode("USD");
        salary.setBaseAmount(new BigDecimal("4000.0000"));
        salary.setBaseCurrencyCode("USD");
        salary.setExchangeRateToBase(BigDecimal.ONE);
        salary.setTransactionDate(LocalDateTime.of(2026, 12, 5, 9, 0));
        salary.setDescription("Salary");

        Transaction transferOut = new Transaction();
        transferOut.setType(TransactionType.TRANSFER_OUT);
        transferOut.setAmount(new BigDecimal("1000.0000"));
        transferOut.setCurrencyCode("USD");
        transferOut.setBaseAmount(new BigDecimal("1000.0000"));
        transferOut.setBaseCurrencyCode("USD");
        transferOut.setExchangeRateToBase(BigDecimal.ONE);
        transferOut.setTransactionDate(LocalDateTime.of(2026, 12, 10, 14, 30));
        transferOut.setDescription("Internal Transfer");

        Transaction rent = new Transaction();
        rent.setType(TransactionType.EXPENSE);
        rent.setAmount(new BigDecimal("1200.0000"));
        rent.setCurrencyCode("USD");
        rent.setBaseAmount(new BigDecimal("1200.0000"));
        rent.setBaseCurrencyCode("USD");
        rent.setExchangeRateToBase(BigDecimal.ONE);
        rent.setTransactionDate(LocalDateTime.of(2026, 12, 12, 18, 45));
        rent.setDescription("Rent");

        LocalDateTime fromDt = from.atStartOfDay();
        LocalDateTime toDtExcl = to.plusDays(1).atStartOfDay();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(usd));
        when(transactionRepository.sumIncomeAndExpenseInPeriod(userId, fromDt, toDtExcl)).thenReturn(List.of(
                new Object[]{TransactionType.INCOME, new BigDecimal("4000.0000")},
                new Object[]{TransactionType.EXPENSE, new BigDecimal("1200.0000")}
        ));
        when(transactionRepository.sumMonthlyIncomeAndExpenseInPeriod(userId, fromDt, toDtExcl)).thenReturn(List.of(
                new Object[]{2026, 12, TransactionType.INCOME, new BigDecimal("4000.0000")},
                new Object[]{2026, 12, TransactionType.EXPENSE, new BigDecimal("1200.0000")}
        ));
        when(transactionRepository.findInPeriodOrdered(userId, fromDt, toDtExcl))
                .thenReturn(List.of(salary, transferOut, rent));
        when(categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)).thenReturn(List.of());
        when(transactionRepository.sumByCategoryAndTypeInPeriod(eq(userId), any(), eq(fromDt), eq(toDtExcl))).thenReturn(List.of());

        // 1. Cash Flow excludes the $1,000 internal transfer
        ReportDtos.CashFlowReportResponse cf = reportService.getCashFlowReport(userId, from, to);
        assertThat(cf.totalInflow()).isEqualTo("4000.00");
        assertThat(cf.totalOutflow()).isEqualTo("1200.00");
        assertThat(cf.netCashFlow()).isEqualTo("2800.00");
        assertThat(cf.periods()).hasSize(1);
        assertThat(cf.periods().getFirst().netCashFlow()).isEqualTo("2800.00");

        // 2. CSV export excludes internal transfer when type=CASH_FLOW
        String csv = new String(reportService.exportCsv(userId, "CASH_FLOW", from, to), StandardCharsets.UTF_8);
        assertThat(csv).contains("Salary").contains("Rent").doesNotContain("Internal Transfer");

        // 3. PDF export produces valid PDF 1.4 binary
        byte[] pdf = reportService.exportPdf(userId, "CASH_FLOW", from, to);
        String pdfHead = new String(pdf, 0, 8, StandardCharsets.ISO_8859_1);
        assertThat(pdfHead).startsWith("%PDF-1.4");
    }

    @Test
    void dashboardExpensesComputesDayWeekMonthAndYearRangesAndDeltas() {
        UUID userId = UUID.randomUUID();
        UUID foodId = UUID.randomUUID();
        LocalDate ref = LocalDate.of(2026, 12, 31); // Thursday

        User user = new User();
        user.setId(userId);
        user.setBaseCurrencyCode("USD");

        Currency usd = mock(Currency.class);
        when(usd.getSymbol()).thenReturn("$");
        when(usd.getMinorUnitDigits()).thenReturn((short) 2);

        Category food = new Category();
        food.setId(foodId);
        food.setName("Food & Dining");
        food.setColor("#E11D48");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(currencyRepository.findById("USD")).thenReturn(Optional.of(usd));
        when(categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)).thenReturn(List.of(food));

        // DAY: 2026-12-31 vs 2026-12-30
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2026, 12, 31).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(new BigDecimal("45.0000"));
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2026, 12, 30).atStartOfDay(), LocalDate.of(2026, 12, 31).atStartOfDay()))
                .thenReturn(new BigDecimal("30.0000"));
        when(transactionRepository.sumByCategoryAndTypeInPeriod(
                userId, TransactionType.EXPENSE, LocalDate.of(2026, 12, 31).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(List.<Object[]>of(new Object[]{foodId, new BigDecimal("45.0000"), 2L}));

        ReportDtos.DashboardExpenseSummaryResponse dayRes = reportService.getDashboardExpenses(userId, "day", ref);
        assertThat(dayRes.period()).isEqualTo("DAY");
        assertThat(dayRes.fromDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(dayRes.toDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(dayRes.totalExpenses()).isEqualTo("45.00");
        assertThat(dayRes.previousTotalExpenses()).isEqualTo("30.00");
        assertThat(dayRes.expenseChangePercent()).isEqualTo("50.0");
        assertThat(dayRes.transactionCount()).isEqualTo(2L);
        assertThat(dayRes.expenseBreakdown()).hasSize(1);

        // WEEK: Mon 2026-12-28 to Sun 2027-01-03 vs Mon 2026-12-21 to Sun 2026-12-27
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2026, 12, 28).atStartOfDay(), LocalDate.of(2027, 1, 4).atStartOfDay()))
                .thenReturn(new BigDecimal("200.0000"));
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2026, 12, 21).atStartOfDay(), LocalDate.of(2026, 12, 28).atStartOfDay()))
                .thenReturn(new BigDecimal("250.0000"));
        when(transactionRepository.sumByCategoryAndTypeInPeriod(
                userId, TransactionType.EXPENSE, LocalDate.of(2026, 12, 28).atStartOfDay(), LocalDate.of(2027, 1, 4).atStartOfDay()))
                .thenReturn(List.<Object[]>of(new Object[]{foodId, new BigDecimal("200.0000"), 5L}));

        ReportDtos.DashboardExpenseSummaryResponse weekRes = reportService.getDashboardExpenses(userId, "WEEK", ref);
        assertThat(weekRes.period()).isEqualTo("WEEK");
        assertThat(weekRes.fromDate()).isEqualTo(LocalDate.of(2026, 12, 28));
        assertThat(weekRes.toDate()).isEqualTo(LocalDate.of(2027, 1, 3));
        assertThat(weekRes.totalExpenses()).isEqualTo("200.00");
        assertThat(weekRes.expenseChangePercent()).isEqualTo("-20.0");
        assertThat(weekRes.transactionCount()).isEqualTo(5L);

        // MONTH: 2026-12-01 to 2026-12-31 vs 2026-11-01 to 2026-11-30
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2026, 12, 1).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(new BigDecimal("1200.0000"));
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2026, 11, 1).atStartOfDay(), LocalDate.of(2026, 12, 1).atStartOfDay()))
                .thenReturn(new BigDecimal("1000.0000"));
        when(transactionRepository.sumByCategoryAndTypeInPeriod(
                userId, TransactionType.EXPENSE, LocalDate.of(2026, 12, 1).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(List.of());

        ReportDtos.DashboardExpenseSummaryResponse monthRes = reportService.getDashboardExpenses(userId, "MONTH", ref);
        assertThat(monthRes.period()).isEqualTo("MONTH");
        assertThat(monthRes.fromDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(monthRes.toDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(monthRes.totalExpenses()).isEqualTo("1200.00");
        assertThat(monthRes.expenseChangePercent()).isEqualTo("20.0");

        // YEAR: 2026-01-01 to 2026-12-31 vs 2025-01-01 to 2025-12-31
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2026, 1, 1).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(new BigDecimal("15000.0000"));
        when(transactionRepository.sumTotalExpensesInPeriod(
                userId, LocalDate.of(2025, 1, 1).atStartOfDay(), LocalDate.of(2026, 1, 1).atStartOfDay()))
                .thenReturn(BigDecimal.ZERO);
        when(transactionRepository.sumByCategoryAndTypeInPeriod(
                userId, TransactionType.EXPENSE, LocalDate.of(2026, 1, 1).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay()))
                .thenReturn(List.<Object[]>of(new Object[]{foodId, new BigDecimal("15000.0000"), 120L}));

        ReportDtos.DashboardExpenseSummaryResponse yearRes = reportService.getDashboardExpenses(userId, "YEAR", ref);
        assertThat(yearRes.period()).isEqualTo("YEAR");
        assertThat(yearRes.fromDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(yearRes.toDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(yearRes.totalExpenses()).isEqualTo("15000.00");
        assertThat(yearRes.expenseChangePercent()).isEqualTo("100.0");
        assertThat(yearRes.transactionCount()).isEqualTo(120L);
    }

    @Test
    void dashboardExpensesRejectsInvalidPeriod() {
        UUID userId = UUID.randomUUID();
        assertThatThrownBy(() -> reportService.getDashboardExpenses(userId, "QUARTER", LocalDate.of(2026, 12, 31)))
                .isInstanceOf(FinoraException.class)
                .hasMessageContaining("DAY, WEEK, MONTH, YEAR");
    }
}
