package com.finora.account;

import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.common.error.FinoraException;
import com.finora.savings.SavingsGoalRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock private AccountRepository accountRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private UserRepository userRepository;
    @Mock private ExchangeRateService exchangeRateService;
    @Mock private SavingsGoalRepository savingsGoalRepository;

    private AccountService accountService;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(accountRepository, currencyRepository, userRepository, exchangeRateService, savingsGoalRepository);
    }

    @Test
    void listAccountsCalculatesAssetsLiabilitiesAndNetWorthCorrectly() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setBaseCurrencyCode("USD");

        Currency usd = mockCurrency("USD", "$", (short) 2);
        Currency khr = mockCurrency("KHR", "៛", (short) 2);

        Account bank = new Account();
        bank.setId(UUID.randomUUID());
        bank.setUserId(userId);
        bank.setName("ABA Bank");
        bank.setType(AccountType.BANK);
        bank.setCurrencyCode("USD");
        bank.setOpeningBalance(new BigDecimal("2000.0000"));
        bank.setCurrentBalance(new BigDecimal("2000.0000"));

        Account walletKhr = new Account();
        walletKhr.setId(UUID.randomUUID());
        walletKhr.setUserId(userId);
        walletKhr.setName("Wing Wallet");
        walletKhr.setType(AccountType.EWALLET);
        walletKhr.setCurrencyCode("KHR");
        walletKhr.setOpeningBalance(new BigDecimal("405000.0000"));
        walletKhr.setCurrentBalance(new BigDecimal("405000.0000"));

        Account creditCard = new Account();
        creditCard.setId(UUID.randomUUID());
        creditCard.setUserId(userId);
        creditCard.setName("Visa Card");
        creditCard.setType(AccountType.CREDIT_CARD);
        creditCard.setCurrencyCode("USD");
        creditCard.setOpeningBalance(new BigDecimal("350.0000"));
        creditCard.setCurrentBalance(new BigDecimal("350.0000"));

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(currencyRepository.findAll()).thenReturn(List.of(usd, khr));
        when(accountRepository.findByUserIdAndArchivedFalseOrderByCreatedAtAsc(userId))
                .thenReturn(List.of(bank, walletKhr, creditCard));
        when(exchangeRateService.getRate(eq("USD"), eq("USD"), any(LocalDate.class)))
                .thenReturn(new ExchangeRateService.RateQuote("USD", "USD", BigDecimal.ONE, LocalDate.now(), "IDENTITY"));
        when(exchangeRateService.getRate(eq("KHR"), eq("USD"), any(LocalDate.class)))
                .thenReturn(new ExchangeRateService.RateQuote("KHR", "USD", new BigDecimal("0.00024691"), LocalDate.now(), "SYSTEM"));

        AccountDtos.AccountsOverviewResponse overview = accountService.listAccounts(userId, false);

        // Assets = 2000 + 100 = 2100.00; Liabilities (Credit Card) = 350.00; Net Worth = 1750.00
        assertThat(overview.totalAssets()).isEqualTo("2100.00");
        assertThat(overview.totalLiabilities()).isEqualTo("350.00");
        assertThat(overview.netWorth()).isEqualTo("1750.00");
        assertThat(overview.accounts()).hasSize(3);
    }

    @Test
    void updateAccountBlocksCurrencyChangeAfterTransactionsExist() {
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Account acct = new Account();
        acct.setId(accountId);
        acct.setUserId(userId);
        acct.setCurrencyCode("USD");

        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(acct));
        when(accountRepository.hasAnyTransactions(accountId)).thenReturn(true);

        assertThatThrownBy(() -> accountService.updateAccount(
                userId, accountId, new AccountDtos.UpdateAccountRequest(null, "KHR", null, null)
        ))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void deleteAccountBlocksWhenReferencedByTransactions() {
        UUID userId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Account acct = new Account();
        acct.setId(accountId);
        acct.setUserId(userId);

        when(accountRepository.findByIdAndUserId(accountId, userId)).thenReturn(Optional.of(acct));
        when(accountRepository.hasAnyTransactions(accountId)).thenReturn(true);

        assertThatThrownBy(() -> accountService.deleteAccount(userId, accountId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(accountRepository, never()).delete(any());
    }

    @Test
    void enforcesStrictUserDataIsolation() {
        UUID userB = UUID.randomUUID();
        UUID userAAccountId = UUID.randomUUID();
        when(accountRepository.findByIdAndUserId(userAAccountId, userB)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accountService.getAccount(userB, userAAccountId))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    private Currency mockCurrency(String code, String symbol, short digits) {
        Currency c = mock(Currency.class);
        lenient().when(c.getCode()).thenReturn(code);
        lenient().when(c.getSymbol()).thenReturn(symbol);
        lenient().when(c.getMinorUnitDigits()).thenReturn(digits);
        return c;
    }
}
