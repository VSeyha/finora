package com.finora.report;

import com.finora.account.AccountService;
import com.finora.budget.BudgetService;
import com.finora.category.CategoryRepository;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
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
}
