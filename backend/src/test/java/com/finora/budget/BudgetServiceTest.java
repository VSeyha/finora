package com.finora.budget;

import com.finora.category.CategoryRepository;
import com.finora.common.currency.CurrencyRepository;
import com.finora.notification.NotificationService;
import com.finora.notification.NotificationType;
import com.finora.transaction.TransactionRepository;
import com.finora.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock private BudgetRepository budgetRepository;
    @Mock private BudgetCategoryRepository budgetCategoryRepository;
    @Mock private BudgetAlertLogRepository alertLogRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private CurrencyRepository currencyRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;

    private BudgetService budgetService;

    @BeforeEach
    void setUp() {
        budgetService = new BudgetService(
                budgetRepository, budgetCategoryRepository, alertLogRepository,
                categoryRepository, transactionRepository, currencyRepository,
                userRepository, notificationService
        );
    }

    @Test
    void fires80PercentAlertOnceAndPreventsDuplicates() {
        UUID userId = UUID.randomUUID();
        UUID budgetId = UUID.randomUUID();
        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);

        Budget budget = new Budget();
        budget.setId(budgetId);
        budget.setUserId(userId);
        budget.setName("December Budget");
        budget.setStartDate(start);
        budget.setEndDate(end);
        budget.setTotalAmount(new BigDecimal("1000.0000"));
        budget.setCurrencyCode("USD");

        when(transactionRepository.sumExpensesByCategoryInPeriod(userId, start.atStartOfDay(), end.plusDays(1).atStartOfDay())).thenReturn(List.of());
        when(budgetCategoryRepository.findByBudgetId(budgetId)).thenReturn(List.of());
        when(transactionRepository.sumTotalExpensesInPeriod(userId, start.atStartOfDay(), end.plusDays(1).atStartOfDay())).thenReturn(new BigDecimal("850.0000"));

        // First evaluation: 80% not sent yet -> sends BUDGET_80
        when(alertLogRepository.existsByBudgetIdAndBudgetCategoryIdIsNullAndThresholdPercentAndPeriodStart(budgetId, (short) 80, start))
                .thenReturn(false)
                .thenReturn(true);

        budgetService.evaluateBudgetAlerts(userId, budget);
        budgetService.evaluateBudgetAlerts(userId, budget);

        verify(alertLogRepository, times(1)).save(any(BudgetAlertLog.class));
        verify(notificationService, times(1)).notifyUser(
                eq(userId), eq(NotificationType.BUDGET_80), contains("80%"), anyString(), eq("BUDGET"), eq(budgetId)
        );
    }
}
