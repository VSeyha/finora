package com.finora.budget;

import com.finora.category.Category;
import com.finora.category.CategoryRepository;
import com.finora.category.CategoryType;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import com.finora.notification.NotificationService;
import com.finora.notification.NotificationType;
import com.finora.transaction.TransactionRepository;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BudgetService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal THRESHOLD_80 = new BigDecimal("80");

    private final BudgetRepository budgetRepository;
    private final BudgetCategoryRepository budgetCategoryRepository;
    private final BudgetAlertLogRepository alertLogRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final CurrencyRepository currencyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public BudgetService(
            BudgetRepository budgetRepository,
            BudgetCategoryRepository budgetCategoryRepository,
            BudgetAlertLogRepository alertLogRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            CurrencyRepository currencyRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.budgetRepository = budgetRepository;
        this.budgetCategoryRepository = budgetCategoryRepository;
        this.alertLogRepository = alertLogRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.currencyRepository = currencyRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<BudgetDtos.BudgetResponse> listBudgets(UUID userId, boolean includeArchived) {
        List<Budget> budgets = includeArchived
                ? budgetRepository.findByUserIdOrderByArchivedAscStartDateDescCreatedAtDesc(userId)
                : budgetRepository.findByUserIdAndArchivedFalseOrderByStartDateDescCreatedAtDesc(userId);
        if (budgets.isEmpty()) {
            return List.of();
        }

        Map<UUID, Category> categories = categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)
                .stream().collect(Collectors.toMap(Category::getId, Function.identity()));
        Map<String, Currency> currencies = currencyRepository.findAll()
                .stream().collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));

        List<UUID> budgetIds = budgets.stream().map(Budget::getId).toList();
        Map<UUID, List<BudgetCategory>> allocationsByBudget = budgetCategoryRepository.findByBudgetIdIn(budgetIds)
                .stream().collect(Collectors.groupingBy(BudgetCategory::getBudgetId));

        Map<PeriodKey, Map<UUID, BigDecimal>> spentByCatCache = new HashMap<>();
        Map<PeriodKey, BigDecimal> totalSpentCache = new HashMap<>();

        return budgets.stream()
                .map(b -> buildResponse(
                        userId,
                        b,
                        categories,
                        currencies,
                        allocationsByBudget.getOrDefault(b.getId(), List.of()),
                        spentByCatCache,
                        totalSpentCache
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public BudgetDtos.BudgetResponse getBudget(UUID userId, UUID budgetId) {
        Budget budget = findOwnedBudget(userId, budgetId);
        Map<UUID, Category> categories = categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)
                .stream().collect(Collectors.toMap(Category::getId, Function.identity()));
        Map<String, Currency> currencies = currencyRepository.findAll()
                .stream().collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        List<BudgetCategory> allocations = budgetCategoryRepository.findByBudgetId(budget.getId());
        return buildResponse(userId, budget, categories, currencies, allocations, new HashMap<>(), new HashMap<>());
    }

    @Transactional
    public BudgetDtos.BudgetResponse createBudget(UUID userId, BudgetDtos.CreateBudgetRequest request) {
        if (request.endDate().isBefore(request.startDate())) {
            throw FinoraException.badRequest("invalid-date-range", "Budget end date must be on or after start date.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        String baseCode = user.getBaseCurrencyCode();

        Budget budget = new Budget();
        budget.setUserId(userId);
        budget.setName(request.name().trim());
        budget.setPeriodType(request.periodType());
        budget.setStartDate(request.startDate());
        budget.setEndDate(request.endDate());
        budget.setTotalAmount(MoneyMath.scaleForStorage(request.totalAmount()));
        budget.setCurrencyCode(baseCode);
        budget = budgetRepository.save(budget);

        if (request.categoryAllocations() != null && !request.categoryAllocations().isEmpty()) {
            saveCategoryAllocations(userId, budget.getId(), request.categoryAllocations());
        }

        evaluateBudgetAlerts(userId, budget);
        return getBudget(userId, budget.getId());
    }

    @Transactional
    public BudgetDtos.BudgetResponse updateBudget(UUID userId, UUID budgetId, BudgetDtos.UpdateBudgetRequest request) {
        Budget budget = findOwnedBudget(userId, budgetId);
        if (request.name() != null && !request.name().isBlank()) budget.setName(request.name().trim());
        if (request.startDate() != null) budget.setStartDate(request.startDate());
        if (request.endDate() != null) budget.setEndDate(request.endDate());
        if (budget.getEndDate().isBefore(budget.getStartDate())) {
            throw FinoraException.badRequest("invalid-date-range", "Budget end date must be on or after start date.");
        }
        if (request.totalAmount() != null) budget.setTotalAmount(MoneyMath.scaleForStorage(request.totalAmount()));
        budgetRepository.save(budget);

        if (request.categoryAllocations() != null) {
            budgetCategoryRepository.deleteByBudgetId(budget.getId());
            if (!request.categoryAllocations().isEmpty()) {
                saveCategoryAllocations(userId, budget.getId(), request.categoryAllocations());
            }
        }

        evaluateBudgetAlerts(userId, budget);
        return getBudget(userId, budget.getId());
    }

    @Transactional
    public void archiveBudget(UUID userId, UUID budgetId) {
        Budget budget = findOwnedBudget(userId, budgetId);
        budget.setArchived(true);
        budgetRepository.save(budget);
    }

    /**
     * Triggered after expense creation/update to check 80% and 100% thresholds (BR-12).
     */
    @Transactional
    public void evaluateAlertsForDate(UUID userId, LocalDate expenseDate) {
        List<Budget> activeBudgets = budgetRepository
                .findByUserIdAndArchivedFalseAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        userId, expenseDate, expenseDate
                );
        for (Budget b : activeBudgets) {
            evaluateBudgetAlerts(userId, b);
        }
    }

    void evaluateBudgetAlerts(UUID userId, Budget budget) {
        Map<UUID, BigDecimal> spentByCategory = loadSpentByCategory(userId, budget.getStartDate(), budget.getEndDate());
        List<BudgetCategory> allocations = budgetCategoryRepository.findByBudgetId(budget.getId());

        // Overall budget spending: if categories are allocated, sum qualifying allocated categories; otherwise all expenses
        BigDecimal totalSpent = allocations.isEmpty()
                ? transactionRepository.sumTotalExpensesInPeriod(
                        userId, budget.getStartDate().atStartOfDay(), budget.getEndDate().plusDays(1).atStartOfDay())
                : allocations.stream()
                        .map(bc -> spentByCategory.getOrDefault(bc.getCategoryId(), BigDecimal.ZERO))
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal overallPct = computePercent(totalSpent, budget.getTotalAmount());
        triggerThresholdIfNeeded(userId, budget, null, budget.getName(), overallPct, (short) 80);
        triggerThresholdIfNeeded(userId, budget, null, budget.getName(), overallPct, (short) 100);

        for (BudgetCategory bc : allocations) {
            BigDecimal catSpent = spentByCategory.getOrDefault(bc.getCategoryId(), BigDecimal.ZERO);
            BigDecimal catPct = computePercent(catSpent, bc.getAllocatedAmount());
            String catName = categoryRepository.findByIdAndUserId(bc.getCategoryId(), userId)
                    .map(Category::getName)
                    .orElse("Category");
            triggerThresholdIfNeeded(userId, budget, bc.getId(), budget.getName() + " · " + catName, catPct, (short) 80);
            triggerThresholdIfNeeded(userId, budget, bc.getId(), budget.getName() + " · " + catName, catPct, (short) 100);
        }
    }

    private void triggerThresholdIfNeeded(
            UUID userId,
            Budget budget,
            UUID budgetCategoryId,
            String label,
            BigDecimal usagePct,
            short threshold
    ) {
        BigDecimal target = threshold == 80 ? THRESHOLD_80 : HUNDRED;
        if (usagePct.compareTo(target) < 0) return;

        boolean alreadySent = (budgetCategoryId == null)
                ? alertLogRepository.existsByBudgetIdAndBudgetCategoryIdIsNullAndThresholdPercentAndPeriodStart(
                        budget.getId(), threshold, budget.getStartDate())
                : alertLogRepository.existsByBudgetIdAndBudgetCategoryIdAndThresholdPercentAndPeriodStart(
                        budget.getId(), budgetCategoryId, threshold, budget.getStartDate());

        if (alreadySent) return;

        BudgetAlertLog logEntry = new BudgetAlertLog();
        logEntry.setUserId(userId);
        logEntry.setBudgetId(budget.getId());
        logEntry.setBudgetCategoryId(budgetCategoryId);
        logEntry.setThresholdPercent(threshold);
        logEntry.setPeriodStart(budget.getStartDate());
        logEntry.setPeriodEnd(budget.getEndDate());
        alertLogRepository.save(logEntry);

        NotificationType notifType = threshold == 100 ? NotificationType.BUDGET_100 : NotificationType.BUDGET_80;
        String title = threshold == 100
                ? "Budget Limit Reached: " + label
                : "Budget Warning (80%): " + label;
        String message = String.format("Spending for %s has reached %s%% of your budget (%s to %s).",
                label, usagePct.setScale(1, RoundingMode.HALF_UP).toPlainString(),
                budget.getStartDate(), budget.getEndDate());

        notificationService.notifyUser(userId, notifType, title, message, "BUDGET", budget.getId());
    }

    private void saveCategoryAllocations(UUID userId, UUID budgetId, List<BudgetDtos.CategoryAllocationRequest> items) {
        Set<UUID> seen = new HashSet<>();
        List<BudgetCategory> entities = new ArrayList<>();
        for (BudgetDtos.CategoryAllocationRequest item : items) {
            if (!seen.add(item.categoryId())) {
                throw FinoraException.badRequest("duplicate-budget-category", "Each category can only appear once per budget.");
            }
            Category cat = categoryRepository.findByIdAndUserId(item.categoryId(), userId)
                    .orElseThrow(() -> FinoraException.notFound("category-not-found", "Category not found."));
            if (cat.getType() != CategoryType.EXPENSE) {
                throw FinoraException.badRequest("invalid-budget-category", "Only EXPENSE categories can be allocated to a budget.");
            }
            BudgetCategory bc = new BudgetCategory();
            bc.setBudgetId(budgetId);
            bc.setCategoryId(cat.getId());
            bc.setAllocatedAmount(MoneyMath.scaleForStorage(item.allocatedAmount()));
            entities.add(bc);
        }
        budgetCategoryRepository.saveAll(entities);
    }

    private record PeriodKey(LocalDate start, LocalDate end) {}

    private BudgetDtos.BudgetResponse buildResponse(
            UUID userId,
            Budget budget,
            Map<UUID, Category> categories,
            Map<String, Currency> currencies,
            List<BudgetCategory> allocations,
            Map<PeriodKey, Map<UUID, BigDecimal>> spentByCatCache,
            Map<PeriodKey, BigDecimal> totalSpentCache
    ) {
        Currency curr = currencies.get(budget.getCurrencyCode());
        int digits = curr != null ? curr.getMinorUnitDigits() : 2;
        String symbol = curr != null ? curr.getSymbol() : budget.getCurrencyCode();

        PeriodKey periodKey = new PeriodKey(budget.getStartDate(), budget.getEndDate());
        List<BudgetDtos.CategoryProgressResponse> catResponses;
        BigDecimal totalSpent;

        if (allocations.isEmpty()) {
            catResponses = List.of();
            totalSpent = totalSpentCache.computeIfAbsent(
                    periodKey,
                    k -> transactionRepository.sumTotalExpensesInPeriod(
                            userId, k.start().atStartOfDay(), k.end().plusDays(1).atStartOfDay())
            );
        } else {
            Map<UUID, BigDecimal> spentByCategory = spentByCatCache.computeIfAbsent(
                    periodKey,
                    k -> loadSpentByCategory(userId, k.start(), k.end())
            );
            catResponses = allocations.stream().map(bc -> {
                Category cat = categories.get(bc.getCategoryId());
                BigDecimal spent = spentByCategory.getOrDefault(bc.getCategoryId(), BigDecimal.ZERO);
                BigDecimal remaining = bc.getAllocatedAmount().subtract(spent);
                BigDecimal pct = computePercent(spent, bc.getAllocatedAmount());
                return new BudgetDtos.CategoryProgressResponse(
                        bc.getId(),
                        bc.getCategoryId(),
                        cat != null ? cat.getName() : "Category",
                        cat != null ? cat.getColor() : "#64748B",
                        MoneyMath.formatAmount(bc.getAllocatedAmount(), digits),
                        MoneyMath.formatAmount(spent, digits),
                        MoneyMath.formatAmount(remaining, digits),
                        pct.setScale(1, RoundingMode.HALF_UP).toPlainString()
                );
            }).toList();
            totalSpent = allocations.stream()
                    .map(bc -> spentByCategory.getOrDefault(bc.getCategoryId(), BigDecimal.ZERO))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        BigDecimal remaining = budget.getTotalAmount().subtract(totalSpent);
        BigDecimal usagePct = computePercent(totalSpent, budget.getTotalAmount());

        return new BudgetDtos.BudgetResponse(
                budget.getId(),
                budget.getName(),
                budget.getPeriodType(),
                budget.getStartDate(),
                budget.getEndDate(),
                budget.getCurrencyCode(),
                symbol,
                MoneyMath.formatAmount(budget.getTotalAmount(), digits),
                MoneyMath.formatAmount(totalSpent, digits),
                MoneyMath.formatAmount(remaining, digits),
                usagePct.setScale(1, RoundingMode.HALF_UP).toPlainString(),
                budget.isArchived(),
                catResponses
        );
    }

    private Map<UUID, BigDecimal> loadSpentByCategory(UUID userId, LocalDate start, LocalDate end) {
        Map<UUID, BigDecimal> map = new HashMap<>();
        for (Object[] row : transactionRepository.sumExpensesByCategoryInPeriod(
                userId, start.atStartOfDay(), end.plusDays(1).atStartOfDay())) {
            if (row[0] instanceof UUID catId && row[1] instanceof BigDecimal sum) {
                map.put(catId, sum);
            }
        }
        return map;
    }

    private BigDecimal computePercent(BigDecimal spent, BigDecimal limit) {
        if (limit == null || limit.signum() <= 0) return BigDecimal.ZERO;
        return spent.multiply(HUNDRED).divide(limit, 2, RoundingMode.HALF_UP);
    }

    private Budget findOwnedBudget(UUID userId, UUID budgetId) {
        return budgetRepository.findByIdAndUserId(budgetId, userId)
                .orElseThrow(() -> FinoraException.notFound("budget-not-found", "Budget not found."));
    }
}
