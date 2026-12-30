package com.finora.transaction;

import com.finora.account.Account;
import com.finora.account.AccountRepository;
import com.finora.account.AccountType;
import com.finora.budget.BudgetService;
import com.finora.category.Category;
import com.finora.category.CategoryRepository;
import com.finora.category.CategoryType;
import com.finora.common.audit.AuditService;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.common.error.FinoraException;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock private TransactionRepository transactionRepository;
    @Mock private TransferRepository transferRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private UserRepository userRepository;
    @Mock private ExchangeRateService exchangeRateService;
    @Mock private AuditService auditService;
    @Mock private BudgetService budgetService;

    private TransactionService transactionService;

    @BeforeEach
    void setUp() {
        transactionService = new TransactionService(
                transactionRepository,
                transferRepository,
                accountRepository,
                categoryRepository,
                currencyRepository,
                userRepository,
                exchangeRateService,
                new AccountBalanceEngine(),
                auditService,
                budgetService
        );
    }

    @Test
    void createExpenseRejectsIncomeCategoryMismatch() {
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();

        Account acct = new Account();
        acct.setId(accountId);
        acct.setUserId(userId);
        acct.setType(AccountType.BANK);
        acct.setCurrencyCode("USD");
        acct.setCurrentBalance(new BigDecimal("500.0000"));

        Category salaryCat = new Category();
        salaryCat.setId(categoryId);
        salaryCat.setUserId(userId);
        salaryCat.setType(CategoryType.INCOME);
        salaryCat.setName("Salary");

        when(accountRepository.findByIdAndUserIdForUpdate(accountId, userId)).thenReturn(Optional.of(acct));
        when(categoryRepository.findByIdAndUserId(categoryId, userId)).thenReturn(Optional.of(salaryCat));

        var req = new TransactionDtos.CreateTransactionRequest(
                TransactionType.EXPENSE, accountId, categoryId,
                new BigDecimal("25.00"), LocalDateTime.now(), "Lunch", null
        );

        assertThatThrownBy(() -> transactionService.createTransaction(userId, req))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createCrossCurrencyTransferUpdatesBothAccountsAtomically() {
        UUID userId = UUID.randomUUID();
        UUID srcId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID dstId = UUID.fromString("00000000-0000-0000-0000-000000000002");

        Account src = new Account();
        src.setId(srcId);
        src.setUserId(userId);
        src.setName("ABA Bank");
        src.setType(AccountType.BANK);
        src.setCurrencyCode("USD");
        src.setCurrentBalance(new BigDecimal("500.0000"));

        Account dst = new Account();
        dst.setId(dstId);
        dst.setUserId(userId);
        dst.setName("Wing Wallet");
        dst.setType(AccountType.EWALLET);
        dst.setCurrencyCode("KHR");
        dst.setCurrentBalance(new BigDecimal("100000.0000"));

        User user = new User();
        user.setId(userId);
        user.setBaseCurrencyCode("USD");

        Currency usd = mockCurrency("USD", "$", (short) 2);
        Currency khr = mockCurrency("KHR", "៛", (short) 2);

        when(accountRepository.findByIdAndUserIdForUpdate(srcId, userId)).thenReturn(Optional.of(src));
        when(accountRepository.findByIdAndUserIdForUpdate(dstId, userId)).thenReturn(Optional.of(dst));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(currencyRepository.findAll()).thenReturn(List.of(usd, khr));
        when(transferRepository.save(any(Transfer.class))).thenAnswer(inv -> {
            Transfer t = inv.getArgument(0);
            t.setId(UUID.randomUUID());
            return t;
        });
        when(exchangeRateService.getRate(eq("KHR"), eq("USD"), any(LocalDate.class)))
                .thenReturn(new ExchangeRateService.RateQuote("KHR", "USD", new BigDecimal("0.00024691"), LocalDate.now(), "SYSTEM"));

        var req = new TransactionDtos.CreateTransferRequest(
                srcId, dstId, new BigDecimal("100.00"), new BigDecimal("4050.00000000"),
                LocalDateTime.of(2026, 12, 24, 14, 30), "Top up KHR wallet"
        );

        TransactionDtos.TransferResponse res = transactionService.createTransfer(userId, req);

        assertThat(src.getCurrentBalance()).isEqualByComparingTo("400.0000");
        assertThat(dst.getCurrentBalance()).isEqualByComparingTo("505000.0000");
        assertThat(res.sourceAmount()).isEqualTo("100.00");
        assertThat(res.destinationAmount()).isEqualTo("405000.00");
        verify(transactionRepository).saveAll(anyList());
        verify(auditService).record(eq(userId), eq("TRANSFER"), any(), eq("TRANSFER"), isNull(), anyMap());
    }

    @Test
    void deleteTransactionReversesBalanceAndSoftDeletesWithAudit() {
        UUID userId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        Account bank = new Account();
        bank.setId(accountId);
        bank.setUserId(userId);
        bank.setType(AccountType.BANK);
        bank.setCurrentBalance(new BigDecimal("475.0000"));

        Transaction tx = new Transaction();
        tx.setId(txId);
        tx.setUserId(userId);
        tx.setAccountId(accountId);
        tx.setType(TransactionType.EXPENSE);
        tx.setAmount(new BigDecimal("25.0000"));
        tx.setCurrencyCode("USD");
        tx.setTransactionDate(LocalDateTime.of(2026, 12, 24, 12, 15));

        when(transactionRepository.findByIdAndUserIdAndDeletedAtIsNull(txId, userId)).thenReturn(Optional.of(tx));
        when(accountRepository.findByIdAndUserIdForUpdate(accountId, userId)).thenReturn(Optional.of(bank));

        transactionService.deleteTransaction(userId, txId);

        assertThat(bank.getCurrentBalance()).isEqualByComparingTo("500.0000");
        assertThat(tx.getDeletedAt()).isNotNull();
        verify(auditService).record(eq(userId), eq("TRANSACTION"), eq(txId), eq("DELETE"), anyMap(), isNull());
    }

    private Currency mockCurrency(String code, String symbol, short digits) {
        Currency c = mock(Currency.class);
        lenient().when(c.getCode()).thenReturn(code);
        lenient().when(c.getSymbol()).thenReturn(symbol);
        lenient().when(c.getMinorUnitDigits()).thenReturn(digits);
        return c;
    }
}
