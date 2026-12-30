package com.finora.savings;

import com.finora.account.Account;
import com.finora.account.AccountRepository;
import com.finora.common.audit.AuditService;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import com.finora.notification.NotificationService;
import com.finora.notification.NotificationType;
import com.finora.transaction.AccountBalanceEngine;
import com.finora.transaction.Transaction;
import com.finora.transaction.TransactionRepository;
import com.finora.transaction.TransactionType;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SavingsService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SavingsGoalRepository goalRepository;
    private final SavingsContributionRepository contributionRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final CurrencyRepository currencyRepository;
    private final UserRepository userRepository;
    private final ExchangeRateService exchangeRateService;
    private final AccountBalanceEngine balanceEngine;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public SavingsService(
            SavingsGoalRepository goalRepository,
            SavingsContributionRepository contributionRepository,
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            CurrencyRepository currencyRepository,
            UserRepository userRepository,
            ExchangeRateService exchangeRateService,
            AccountBalanceEngine balanceEngine,
            NotificationService notificationService,
            AuditService auditService
    ) {
        this.goalRepository = goalRepository;
        this.contributionRepository = contributionRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.currencyRepository = currencyRepository;
        this.userRepository = userRepository;
        this.exchangeRateService = exchangeRateService;
        this.balanceEngine = balanceEngine;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SavingsDtos.GoalResponse> listGoals(UUID userId) {
        Map<String, Currency> currencies = currencyRepository.findAll()
                .stream().collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        return goalRepository.findByUserIdOrderByStatusAscCreatedAtDesc(userId).stream()
                .map(g -> toResponse(g, currencies, List.of()))
                .toList();
    }

    @Transactional(readOnly = true)
    public SavingsDtos.GoalResponse getGoal(UUID userId, UUID goalId) {
        SavingsGoal goal = findOwnedGoal(userId, goalId);
        Map<String, Currency> currencies = currencyRepository.findAll()
                .stream().collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        Map<UUID, Account> accounts = accountRepository.findByUserIdOrderByArchivedAscCreatedAtAsc(userId)
                .stream().collect(Collectors.toMap(Account::getId, Function.identity()));

        List<SavingsDtos.ContributionResponse> contributions = contributionRepository
                .findBySavingsGoalIdAndUserIdAndDeletedAtIsNullOrderByContributionDateDescCreatedAtDesc(goalId, userId)
                .stream()
                .map(c -> toContributionResponse(c, accounts.get(c.getSourceAccountId()), currencies))
                .toList();

        return toResponse(goal, currencies, contributions);
    }

    @Transactional
    public SavingsDtos.GoalResponse createGoal(UUID userId, SavingsDtos.CreateGoalRequest request) {
        String code = request.currencyCode().trim().toUpperCase();
        Currency currency = currencyRepository.findById(code)
                .filter(Currency::isActive)
                .orElseThrow(() -> FinoraException.badRequest("invalid-currency", "Unsupported currency: " + code));

        SavingsGoal goal = new SavingsGoal();
        goal.setUserId(userId);
        goal.setName(request.name().trim());
        goal.setTargetAmount(MoneyMath.scaleForStorage(
                MoneyMath.scaleForCurrency(request.targetAmount(), currency.getMinorUnitDigits())
        ));
        goal.setCurrentAmount(BigDecimal.ZERO.setScale(MoneyMath.INTERNAL_SCALE, MoneyMath.ROUNDING));
        goal.setCurrencyCode(code);
        goal.setDeadline(request.deadline());
        goal.setDescription(trimToNull(request.description()));
        goal.setStatus(SavingsGoalStatus.ACTIVE);
        goal = goalRepository.save(goal);

        return toResponse(goal, Map.of(code, currency), List.of());
    }

    @Transactional
    public SavingsDtos.GoalResponse updateGoal(UUID userId, UUID goalId, SavingsDtos.UpdateGoalRequest request) {
        SavingsGoal goal = findOwnedGoal(userId, goalId);
        if (request.name() != null && !request.name().isBlank()) goal.setName(request.name().trim());
        if (request.targetAmount() != null) {
            goal.setTargetAmount(MoneyMath.scaleForStorage(request.targetAmount()));
            syncCompletionStatus(userId, goal);
        }
        if (request.deadline() != null) goal.setDeadline(request.deadline());
        if (request.description() != null) goal.setDescription(trimToNull(request.description()));
        if (request.status() != null) goal.setStatus(request.status());
        goalRepository.save(goal);
        return getGoal(userId, goalId);
    }

    /**
     * Bucket allocation model (FR-07-002..005, BR-13, BR-14):
     * Deducts from source account available balance and allocates into savings goal bucket.
     * Linked SAVINGS_CONTRIBUTION transaction is excluded from Income/Expense reports.
     */
    @Transactional
    public SavingsDtos.GoalResponse addContribution(UUID userId, UUID goalId, SavingsDtos.AddContributionRequest request) {
        SavingsGoal goal = findOwnedGoal(userId, goalId);
        if (goal.getStatus() == SavingsGoalStatus.CANCELLED) {
            throw FinoraException.conflict("goal-cancelled", "Cannot contribute to a cancelled savings goal.");
        }

        Account sourceAccount = accountRepository.findByIdAndUserIdForUpdate(request.sourceAccountId(), userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Funding account not found."));
        if (sourceAccount.isArchived()) {
            throw FinoraException.conflict("account-archived", "Archived accounts cannot fund savings contributions.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        Map<String, Currency> currencies = currencyRepository.findAll()
                .stream().collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));

        int srcDigits = minorDigits(currencies, sourceAccount.getCurrencyCode());
        int goalDigits = minorDigits(currencies, goal.getCurrencyCode());
        int baseDigits = minorDigits(currencies, user.getBaseCurrencyCode());

        BigDecimal sourceAmount = MoneyMath.scaleForStorage(MoneyMath.scaleForCurrency(request.amount(), srcDigits));
        BigDecimal fxRate = resolveFxRate(
                sourceAccount.getCurrencyCode(), goal.getCurrencyCode(),
                request.contributionDate(), request.exchangeRate()
        );
        BigDecimal convertedAmount = MoneyMath.scaleForStorage(MoneyMath.convert(sourceAmount, fxRate, goalDigits));

        // Deduct from funding account
        balanceEngine.apply(sourceAccount, TransactionType.SAVINGS_CONTRIBUTION, sourceAmount);
        accountRepository.save(sourceAccount);

        SavingsContribution contrib = new SavingsContribution();
        contrib.setUserId(userId);
        contrib.setSavingsGoalId(goal.getId());
        contrib.setSourceAccountId(sourceAccount.getId());
        contrib.setAmount(sourceAmount);
        contrib.setSourceCurrencyCode(sourceAccount.getCurrencyCode());
        contrib.setGoalCurrencyCode(goal.getCurrencyCode());
        contrib.setExchangeRate(fxRate);
        contrib.setConvertedAmount(convertedAmount);
        contrib.setContributionDate(request.contributionDate());
        contrib.setNote(trimToNull(request.note()));
        contrib = contributionRepository.save(contrib);

        // Linked ledger allocation entry (excluded from Income & Expense totals)
        BigDecimal srcToBase = resolveFxRate(sourceAccount.getCurrencyCode(), user.getBaseCurrencyCode(), request.contributionDate(), null);
        Transaction ledgerTx = new Transaction();
        ledgerTx.setUserId(userId);
        ledgerTx.setAccountId(sourceAccount.getId());
        ledgerTx.setSavingsContributionId(contrib.getId());
        ledgerTx.setType(TransactionType.SAVINGS_CONTRIBUTION);
        ledgerTx.setAmount(sourceAmount);
        ledgerTx.setCurrencyCode(sourceAccount.getCurrencyCode());
        ledgerTx.setBaseCurrencyCode(user.getBaseCurrencyCode());
        ledgerTx.setExchangeRateToBase(srcToBase);
        ledgerTx.setBaseAmount(MoneyMath.scaleForStorage(MoneyMath.convert(sourceAmount, srcToBase, baseDigits)));
        ledgerTx.setTransactionDate(request.contributionDate().equals(LocalDate.now())
                ? java.time.LocalDateTime.now().withNano(0)
                : request.contributionDate().atStartOfDay());
        ledgerTx.setDescription(contrib.getNote() != null ? contrib.getNote() : "Savings allocation → " + goal.getName());
        transactionRepository.save(ledgerTx);

        // Update goal progress & auto-complete if target reached (BR-14)
        goal.setCurrentAmount(goal.getCurrentAmount().add(convertedAmount));
        syncCompletionStatus(userId, goal);
        goalRepository.save(goal);

        auditService.record(userId, "SAVINGS_CONTRIBUTION", contrib.getId(), "CONTRIBUTION", null, Map.of(
                "savingsGoalId", goal.getId().toString(),
                "sourceAccountId", sourceAccount.getId().toString(),
                "amount", sourceAmount.toPlainString(),
                "convertedAmount", convertedAmount.toPlainString()
        ));

        return getGoal(userId, goalId);
    }

    @Transactional
    public SavingsDtos.GoalResponse deleteContribution(UUID userId, UUID goalId, UUID contributionId) {
        SavingsGoal goal = findOwnedGoal(userId, goalId);
        SavingsContribution contrib = contributionRepository
                .findByIdAndSavingsGoalIdAndUserIdAndDeletedAtIsNull(contributionId, goalId, userId)
                .orElseThrow(() -> FinoraException.notFound("contribution-not-found", "Savings contribution not found."));

        Account sourceAccount = accountRepository.findByIdAndUserIdForUpdate(contrib.getSourceAccountId(), userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Funding account not found."));

        // Reverse funding account deduction
        balanceEngine.reverse(sourceAccount, TransactionType.SAVINGS_CONTRIBUTION, contrib.getAmount());
        accountRepository.save(sourceAccount);

        Instant now = Instant.now();
        contrib.setDeletedAt(now);
        contributionRepository.save(contrib);

        transactionRepository.findBySavingsContributionIdAndUserIdAndDeletedAtIsNull(contributionId, userId)
                .ifPresent(tx -> {
                    tx.setDeletedAt(now);
                    transactionRepository.save(tx);
                });

        BigDecimal nextSaved = goal.getCurrentAmount().subtract(contrib.getConvertedAmount());
        goal.setCurrentAmount(nextSaved.signum() < 0 ? BigDecimal.ZERO : nextSaved);
        if (goal.getStatus() == SavingsGoalStatus.COMPLETED && goal.getCurrentAmount().compareTo(goal.getTargetAmount()) < 0) {
            goal.setStatus(SavingsGoalStatus.ACTIVE);
            goal.setCompletedAt(null);
        }
        goalRepository.save(goal);

        auditService.record(userId, "SAVINGS_CONTRIBUTION", contrib.getId(), "DELETE", Map.of(
                "amount", contrib.getAmount().toPlainString()
        ), null);

        return getGoal(userId, goalId);
    }

    private void syncCompletionStatus(UUID userId, SavingsGoal goal) {
        if (goal.getStatus() == SavingsGoalStatus.ACTIVE && goal.getCurrentAmount().compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus(SavingsGoalStatus.COMPLETED);
            goal.setCompletedAt(Instant.now());
            notificationService.notifyUser(
                    userId,
                    NotificationType.SAVINGS_COMPLETED,
                    "Savings Goal Achieved: " + goal.getName(),
                    "Congratulations! You reached your savings target for " + goal.getName() + ".",
                    "SAVINGS_GOAL",
                    goal.getId()
            );
        }
    }

    private SavingsDtos.GoalResponse toResponse(
            SavingsGoal goal,
            Map<String, Currency> currencies,
            List<SavingsDtos.ContributionResponse> contributions
    ) {
        Currency curr = currencies.get(goal.getCurrencyCode());
        int digits = curr != null ? curr.getMinorUnitDigits() : 2;
        String symbol = curr != null ? curr.getSymbol() : goal.getCurrencyCode();

        BigDecimal remaining = goal.getTargetAmount().subtract(goal.getCurrentAmount());
        if (remaining.signum() < 0) remaining = BigDecimal.ZERO;

        // FR-07-003: Progress must not exceed 100% in completion indicator
        BigDecimal rawPct = goal.getTargetAmount().signum() > 0
                ? goal.getCurrentAmount().multiply(HUNDRED).divide(goal.getTargetAmount(), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal cappedPct = rawPct.compareTo(HUNDRED) > 0 ? HUNDRED.setScale(1, RoundingMode.HALF_UP) : rawPct;

        return new SavingsDtos.GoalResponse(
                goal.getId(),
                goal.getName(),
                goal.getCurrencyCode(),
                symbol,
                MoneyMath.formatAmount(goal.getTargetAmount(), digits),
                MoneyMath.formatAmount(goal.getCurrentAmount(), digits),
                MoneyMath.formatAmount(remaining, digits),
                cappedPct.toPlainString(),
                goal.getDeadline(),
                goal.getDescription(),
                goal.getStatus(),
                goal.getCompletedAt(),
                contributions
        );
    }

    private SavingsDtos.ContributionResponse toContributionResponse(
            SavingsContribution c,
            Account account,
            Map<String, Currency> currencies
    ) {
        int srcDigits = minorDigits(currencies, c.getSourceCurrencyCode());
        int goalDigits = minorDigits(currencies, c.getGoalCurrencyCode());
        return new SavingsDtos.ContributionResponse(
                c.getId(),
                c.getSourceAccountId(),
                account != null ? account.getName() : "Account",
                MoneyMath.formatAmount(c.getAmount(), srcDigits),
                c.getSourceCurrencyCode(),
                MoneyMath.formatAmount(c.getConvertedAmount(), goalDigits),
                c.getGoalCurrencyCode(),
                c.getExchangeRate().toPlainString(),
                c.getContributionDate(),
                c.getNote(),
                c.getCreatedAt()
        );
    }

    private BigDecimal resolveFxRate(String from, String to, LocalDate date, BigDecimal explicit) {
        if (from.equalsIgnoreCase(to)) {
            return BigDecimal.ONE.setScale(MoneyMath.RATE_SCALE, MoneyMath.ROUNDING);
        }
        if (explicit != null) {
            return explicit.setScale(MoneyMath.RATE_SCALE, MoneyMath.ROUNDING);
        }
        return exchangeRateService.getRate(from, to, date).rate();
    }

    private int minorDigits(Map<String, Currency> currencies, String code) {
        Currency c = currencies.get(code);
        return c != null ? c.getMinorUnitDigits() : 2;
    }

    private SavingsGoal findOwnedGoal(UUID userId, UUID goalId) {
        return goalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> FinoraException.notFound("savings-goal-not-found", "Savings goal not found."));
    }

    private String trimToNull(String val) {
        if (val == null || val.isBlank()) return null;
        return val.trim();
    }
}
