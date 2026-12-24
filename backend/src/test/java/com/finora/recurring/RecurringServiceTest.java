package com.finora.recurring;

import com.finora.account.AccountRepository;
import com.finora.category.CategoryRepository;
import com.finora.common.audit.AuditService;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.error.FinoraException;
import com.finora.notification.NotificationService;
import com.finora.notification.NotificationType;
import com.finora.transaction.TransactionService;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecurringServiceTest {

    @Mock private RecurringRuleRepository ruleRepository;
    @Mock private RecurringExecutionRepository executionRepository;
    @Mock private AccountRepository accountRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private TransactionService transactionService;
    @Mock private NotificationService notificationService;
    @Mock private AuditService auditService;

    private RecurringService recurringService;

    @BeforeEach
    void setUp() {
        recurringService = new RecurringService(
                ruleRepository, executionRepository, accountRepository,
                categoryRepository, currencyRepository, transactionService,
                new RecurringDateCalculator(), notificationService, auditService,
                Optional.empty()
        );
    }

    @Test
    void skipsDuplicateExecutionForSameScheduledDate() {
        UUID userId = UUID.randomUUID();
        UUID ruleId = UUID.randomUUID();
        LocalDate dueDate = LocalDate.of(2026, 12, 1);

        RecurringRule rule = new RecurringRule();
        rule.setId(ruleId);
        rule.setUserId(userId);
        rule.setFrequency(RecurringFrequency.MONTHLY);
        rule.setAnchorDay((short) 1);
        rule.setNextExecutionDate(dueDate);
        rule.setStatus(RecurringRuleStatus.ACTIVE);

        RecurringExecution existing = new RecurringExecution();
        existing.setId(UUID.randomUUID());
        existing.setRecurringRuleId(ruleId);
        existing.setScheduledDate(dueDate);
        existing.setStatus(RecurringExecutionStatus.SUCCESS);

        when(executionRepository.existsByRecurringRuleIdAndScheduledDate(ruleId, dueDate)).thenReturn(true);
        when(executionRepository.findByRecurringRuleIdAndUserIdOrderByScheduledDateDescExecutedAtDesc(ruleId, userId))
                .thenReturn(List.of(existing));

        RecurringExecution result = recurringService.executeRuleOccurrence(rule, dueDate);

        assertThat(result.getStatus()).isEqualTo(RecurringExecutionStatus.SUCCESS);
        assertThat(rule.getNextExecutionDate()).isEqualTo(LocalDate.of(2027, 1, 1));
        verify(transactionService, never()).createTransaction(any(), any());
    }

    @Test
    void logsFailedExecutionNotifiesUserAdvancesDateAndAllowsRetry() {
        UUID userId = UUID.randomUUID();
        UUID ruleId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        LocalDate dueDate = LocalDate.of(2026, 12, 1);

        RecurringRule rule = new RecurringRule();
        rule.setId(ruleId);
        rule.setUserId(userId);
        rule.setAccountId(UUID.randomUUID());
        rule.setCategoryId(UUID.randomUUID());
        rule.setType(RecurringRuleType.EXPENSE);
        rule.setAmount(new BigDecimal("800.0000"));
        rule.setCurrencyCode("USD");
        rule.setDescription("House Rent");
        rule.setFrequency(RecurringFrequency.MONTHLY);
        rule.setAnchorDay((short) 1);
        rule.setNextExecutionDate(dueDate);
        rule.setStatus(RecurringRuleStatus.ACTIVE);

        when(executionRepository.existsByRecurringRuleIdAndScheduledDate(ruleId, dueDate)).thenReturn(false);
        when(transactionService.createTransaction(eq(userId), any()))
                .thenThrow(new FinoraException(HttpStatus.UNPROCESSABLE_ENTITY, "insufficient-funds", "Insufficient funds"));
        when(executionRepository.save(any(RecurringExecution.class))).thenAnswer(inv -> {
            RecurringExecution e = inv.getArgument(0);
            if (e.getId() == null) e.setId(execId);
            return e;
        });

        // 1. Scheduled attempt fails -> logs FAILED, notifies user, advances nextExecutionDate to Jan 1
        RecurringExecution failed = recurringService.executeRuleOccurrence(rule, dueDate);
        assertThat(failed.getStatus()).isEqualTo(RecurringExecutionStatus.FAILED);
        assertThat(failed.getErrorMessage()).contains("Insufficient funds");
        assertThat(rule.getNextExecutionDate()).isEqualTo(LocalDate.of(2027, 1, 1));
        verify(notificationService).notifyUser(
                eq(userId), eq(NotificationType.RECURRING_FAILED), anyString(), contains("House Rent"), eq("RECURRING_RULE"), eq(ruleId)
        );

        // 2. Manual retry after user deposits funds -> succeeds and increments retryCount
        reset(transactionService);
        when(ruleRepository.findByIdAndUserId(ruleId, userId)).thenReturn(Optional.of(rule));
        when(executionRepository.findByIdAndRecurringRuleIdAndUserId(execId, ruleId, userId)).thenReturn(Optional.of(failed));

        var retried = recurringService.retryExecution(userId, ruleId, execId);
        assertThat(retried.status()).isEqualTo(RecurringExecutionStatus.SUCCESS);
        assertThat(retried.retryCount()).isEqualTo(1);
        assertThat(retried.errorMessage()).isNull();
    }
}
