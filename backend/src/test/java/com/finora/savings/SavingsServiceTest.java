package com.finora.savings;

import com.finora.account.Account;
import com.finora.account.AccountRepository;
import com.finora.account.AccountType;
import com.finora.common.audit.AuditService;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.notification.NotificationService;
import com.finora.notification.NotificationType;
import com.finora.transaction.AccountBalanceEngine;
import com.finora.transaction.TransactionRepository;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SavingsServiceTest {

    @Mock private SavingsGoalRepository goalRepository;
    @Mock private SavingsContributionRepository contributionRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private UserRepository userRepository;
    @Mock private ExchangeRateService exchangeRateService;
    @Mock private NotificationService notificationService;
    @Mock private AuditService auditService;

    private SavingsService savingsService;

    @BeforeEach
    void setUp() {
        savingsService = new SavingsService(
                goalRepository, contributionRepository, accountRepository,
                transactionRepository, currencyRepository, userRepository,
                exchangeRateService, new AccountBalanceEngine(),
                notificationService, auditService
        );
    }

    @Test
    void contributionAllocatesFundsAutoCompletesGoalAndCapsProgressAt100() {
        UUID userId = UUID.randomUUID();
        UUID goalId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        SavingsGoal goal = new SavingsGoal();
        goal.setId(goalId);
        goal.setUserId(userId);
        goal.setName("Emergency Fund");
        goal.setCurrencyCode("USD");
        goal.setTargetAmount(new BigDecimal("1000.0000"));
        goal.setCurrentAmount(new BigDecimal("800.0000"));
        goal.setStatus(SavingsGoalStatus.ACTIVE);

        Account bank = new Account();
        bank.setId(accountId);
        bank.setUserId(userId);
        bank.setName("ABA Bank");
        bank.setType(AccountType.BANK);
        bank.setCurrencyCode("USD");
        bank.setCurrentBalance(new BigDecimal("500.0000"));

        User user = new User();
        user.setId(userId);
        user.setBaseCurrencyCode("USD");

        Currency usd = mock(Currency.class);
        lenient().when(usd.getCode()).thenReturn("USD");
        lenient().when(usd.getSymbol()).thenReturn("$");
        lenient().when(usd.getMinorUnitDigits()).thenReturn((short) 2);

        when(goalRepository.findByIdAndUserId(goalId, userId)).thenReturn(Optional.of(goal));
        when(accountRepository.findByIdAndUserIdForUpdate(accountId, userId)).thenReturn(Optional.of(bank));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(currencyRepository.findAll()).thenReturn(List.of(usd));
        when(accountRepository.findByUserIdOrderByArchivedAscCreatedAtAsc(userId)).thenReturn(List.of(bank));
        when(contributionRepository.save(any(SavingsContribution.class))).thenAnswer(inv -> {
            SavingsContribution c = inv.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });
        when(contributionRepository.findBySavingsGoalIdAndUserIdAndDeletedAtIsNullOrderByContributionDateDescCreatedAtDesc(goalId, userId))
                .thenReturn(List.of());

        // Contribute $300 (pushes saved to $1,100 on $1,000 target)
        SavingsDtos.GoalResponse res = savingsService.addContribution(
                userId, goalId,
                new SavingsDtos.AddContributionRequest(accountId, new BigDecimal("300.00"), null, LocalDate.of(2026, 12, 24), "Final push")
        );

        assertThat(bank.getCurrentBalance()).isEqualByComparingTo("200.0000");
        assertThat(goal.getCurrentAmount()).isEqualByComparingTo("1100.0000");
        assertThat(goal.getStatus()).isEqualTo(SavingsGoalStatus.COMPLETED);
        assertThat(res.progressPercent()).isEqualTo("100.0");
        assertThat(res.remainingAmount()).isEqualTo("0.00");
        verify(notificationService).notifyUser(
                eq(userId), eq(NotificationType.SAVINGS_COMPLETED), contains("Emergency Fund"), anyString(), eq("SAVINGS_GOAL"), eq(goalId)
        );
    }
}
