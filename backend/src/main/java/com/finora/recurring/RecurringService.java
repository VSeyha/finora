package com.finora.recurring;

import com.finora.account.Account;
import com.finora.account.AccountRepository;
import com.finora.category.Category;
import com.finora.category.CategoryRepository;
import com.finora.category.CategoryType;
import com.finora.common.audit.AuditService;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import com.finora.notification.NotificationService;
import com.finora.notification.NotificationType;
import com.finora.transaction.TransactionDtos;
import com.finora.transaction.TransactionService;
import com.finora.transaction.TransactionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RecurringService {

    private static final Logger log = LoggerFactory.getLogger(RecurringService.class);

    private final RecurringRuleRepository ruleRepository;
    private final RecurringExecutionRepository executionRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;
    private final TransactionService transactionService;
    private final RecurringDateCalculator dateCalculator;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final TransactionTemplate requiresNewTemplate;

    public RecurringService(
            RecurringRuleRepository ruleRepository,
            RecurringExecutionRepository executionRepository,
            AccountRepository accountRepository,
            CategoryRepository categoryRepository,
            CurrencyRepository currencyRepository,
            TransactionService transactionService,
            RecurringDateCalculator dateCalculator,
            NotificationService notificationService,
            AuditService auditService,
            Optional<PlatformTransactionManager> transactionManager
    ) {
        this.ruleRepository = ruleRepository;
        this.executionRepository = executionRepository;
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRepository = currencyRepository;
        this.transactionService = transactionService;
        this.dateCalculator = dateCalculator;
        this.notificationService = notificationService;
        this.auditService = auditService;
        if (transactionManager.isPresent()) {
            TransactionTemplate tpl = new TransactionTemplate(transactionManager.get());
            tpl.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            this.requiresNewTemplate = tpl;
        } else {
            this.requiresNewTemplate = null;
        }
    }

    @Transactional(readOnly = true)
    public List<RecurringDtos.RecurringRuleResponse> listRules(UUID userId, RecurringRuleStatus status) {
        List<RecurringRule> rules = status != null
                ? ruleRepository.findByUserIdAndStatusOrderByNextExecutionDateAsc(userId, status)
                : ruleRepository.findByUserIdOrderByStatusAscNextExecutionDateAsc(userId);
        return toResponses(userId, rules);
    }

    @Transactional
    public RecurringDtos.RecurringRuleResponse createRule(UUID userId, RecurringDtos.CreateRecurringRuleRequest request) {
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw FinoraException.badRequest("invalid-date-range", "End date must be on or after start date.");
        }

        Account account = accountRepository.findByIdAndUserId(request.accountId(), userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Financial account not found."));
        if (account.isArchived()) {
            throw FinoraException.conflict("account-archived", "Archived accounts cannot be used for recurring rules.");
        }

        if (request.type() == RecurringRuleType.TRANSFER) {
            if (request.destinationAccountId() == null) {
                throw FinoraException.badRequest("destination-required", "Destination account is required for recurring transfers.");
            }
            if (request.destinationAccountId().equals(request.accountId())) {
                throw FinoraException.badRequest("same-account-transfer", "Source and destination accounts must be different.");
            }
            Account dest = accountRepository.findByIdAndUserId(request.destinationAccountId(), userId)
                    .orElseThrow(() -> FinoraException.notFound("account-not-found", "Destination account not found."));
            if (dest.isArchived()) {
                throw FinoraException.conflict("account-archived", "Destination account is archived.");
            }
        } else {
            if (request.categoryId() == null) {
                throw FinoraException.badRequest("category-required", "Category is required for recurring income/expense.");
            }
            Category category = categoryRepository.findByIdAndUserId(request.categoryId(), userId)
                    .orElseThrow(() -> FinoraException.notFound("category-not-found", "Category not found."));
            if (request.type() == RecurringRuleType.INCOME && category.getType() != CategoryType.INCOME) {
                throw FinoraException.badRequest("category-type-mismatch", "Income recurring rules require an INCOME category.");
            }
            if (request.type() == RecurringRuleType.EXPENSE && category.getType() != CategoryType.EXPENSE) {
                throw FinoraException.badRequest("category-type-mismatch", "Expense recurring rules require an EXPENSE category.");
            }
        }

        Currency currency = currencyRepository.findById(account.getCurrencyCode()).orElse(null);
        int digits = currency != null ? currency.getMinorUnitDigits() : 2;
        BigDecimal scaledAmount = MoneyMath.scaleForStorage(MoneyMath.scaleForCurrency(request.amount(), digits));

        int anchorDay = request.anchorDay() != null ? request.anchorDay() : request.startDate().getDayOfMonth();

        RecurringRule rule = new RecurringRule();
        rule.setUserId(userId);
        rule.setAccountId(account.getId());
        rule.setDestinationAccountId(request.type() == RecurringRuleType.TRANSFER ? request.destinationAccountId() : null);
        rule.setCategoryId(request.type() == RecurringRuleType.TRANSFER ? null : request.categoryId());
        rule.setType(request.type());
        rule.setAmount(scaledAmount);
        rule.setCurrencyCode(account.getCurrencyCode());
        rule.setDescription(trimToNull(request.description()));
        rule.setFrequency(request.frequency());
        rule.setAnchorDay((short) anchorDay);
        rule.setStartDate(request.startDate());
        rule.setEndDate(request.endDate());
        rule.setNextExecutionDate(request.startDate());
        rule.setStatus(RecurringRuleStatus.ACTIVE);
        rule.setReminderDaysBefore(request.reminderDaysBefore() != null ? request.reminderDaysBefore().shortValue() : 0);

        rule = ruleRepository.save(rule);
        return toResponses(userId, List.of(rule)).getFirst();
    }

    @Transactional
    public RecurringDtos.RecurringRuleResponse updateRule(UUID userId, UUID ruleId, RecurringDtos.UpdateRecurringRuleRequest request) {
        RecurringRule rule = findOwnedRule(userId, ruleId);
        if (request.amount() != null) {
            rule.setAmount(MoneyMath.scaleForStorage(request.amount()));
        }
        if (request.description() != null) {
            rule.setDescription(trimToNull(request.description()));
        }
        if (request.endDate() != null) {
            if (request.endDate().isBefore(rule.getStartDate())) {
                throw FinoraException.badRequest("invalid-date-range", "End date must be on or after start date.");
            }
            rule.setEndDate(request.endDate());
        }
        if (request.reminderDaysBefore() != null) {
            rule.setReminderDaysBefore(request.reminderDaysBefore().shortValue());
        }
        rule = ruleRepository.save(rule);
        return toResponses(userId, List.of(rule)).getFirst();
    }

    @Transactional
    public RecurringDtos.RecurringRuleResponse pauseRule(UUID userId, UUID ruleId) {
        RecurringRule rule = findOwnedRule(userId, ruleId);
        if (rule.getStatus() == RecurringRuleStatus.ACTIVE) {
            rule.setStatus(RecurringRuleStatus.PAUSED);
            rule = ruleRepository.save(rule);
        }
        return toResponses(userId, List.of(rule)).getFirst();
    }

    @Transactional
    public RecurringDtos.RecurringRuleResponse resumeRule(UUID userId, UUID ruleId) {
        RecurringRule rule = findOwnedRule(userId, ruleId);
        if (rule.getStatus() == RecurringRuleStatus.PAUSED) {
            rule.setStatus(RecurringRuleStatus.ACTIVE);
            rule = ruleRepository.save(rule);
        }
        return toResponses(userId, List.of(rule)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<RecurringDtos.RecurringExecutionResponse> listExecutions(UUID userId, UUID ruleId) {
        findOwnedRule(userId, ruleId);
        return executionRepository.findByRecurringRuleIdAndUserIdOrderByScheduledDateDescExecutedAtDesc(ruleId, userId)
                .stream().map(RecurringDtos.RecurringExecutionResponse::from).toList();
    }

    /**
     * Trigger a single due occurrence immediately (for user/demo convenience) while preserving BR-15 idempotency.
     */
    @Transactional
    public RecurringDtos.RecurringExecutionResponse runNow(UUID userId, UUID ruleId) {
        RecurringRule rule = findOwnedRule(userId, ruleId);
        if (rule.getStatus() != RecurringRuleStatus.ACTIVE) {
            throw FinoraException.conflict("rule-not-active", "Only ACTIVE recurring rules can be executed.");
        }
        RecurringExecution exec = executeRuleOccurrence(rule, rule.getNextExecutionDate());
        return RecurringDtos.RecurringExecutionResponse.from(exec);
    }

    /**
     * Controlled manual retry of a previously FAILED occurrence (FR-08-006).
     */
    @Transactional
    public RecurringDtos.RecurringExecutionResponse retryExecution(UUID userId, UUID ruleId, UUID executionId) {
        RecurringRule rule = findOwnedRule(userId, ruleId);
        RecurringExecution exec = executionRepository.findByIdAndRecurringRuleIdAndUserId(executionId, ruleId, userId)
                .orElseThrow(() -> FinoraException.notFound("execution-not-found", "Recurring execution not found."));

        if (exec.getStatus() == RecurringExecutionStatus.SUCCESS) {
            throw FinoraException.conflict("already-succeeded", "This scheduled occurrence already succeeded.");
        }

        exec.setRetryCount((short) (exec.getRetryCount() + 1));
        exec.setExecutedAt(Instant.now());
        try {
            postFinancialEntryInIsolatedTx(rule, exec.getScheduledDate());
            exec.setStatus(RecurringExecutionStatus.SUCCESS);
            exec.setErrorMessage(null);
            auditService.record(userId, "RECURRING_EXECUTION", exec.getId(), "RECURRING_EXECUTE", null, Map.of(
                    "ruleId", rule.getId().toString(),
                    "scheduledDate", exec.getScheduledDate().toString(),
                    "retryCount", exec.getRetryCount()
            ));
        } catch (Exception ex) {
            exec.setStatus(RecurringExecutionStatus.FAILED);
            exec.setErrorMessage(ex.getMessage());
        }
        exec = executionRepository.save(exec);
        return RecurringDtos.RecurringExecutionResponse.from(exec);
    }

    /**
     * Called by ShedLock scheduler to process all due ACTIVE rules up to today.
     */
    @Transactional
    public int processAllDueRules(LocalDate asOfDate) {
        List<RecurringRule> dueRules = ruleRepository.findByStatusAndNextExecutionDateLessThanEqual(
                RecurringRuleStatus.ACTIVE, asOfDate
        );
        int processed = 0;
        for (RecurringRule rule : dueRules) {
            // Process one due occurrence per cycle (bounded to avoid runaway loops on very old start dates)
            int safetyCap = 0;
            while (rule.getStatus() == RecurringRuleStatus.ACTIVE
                    && !rule.getNextExecutionDate().isAfter(asOfDate)
                    && safetyCap < 12) {
                executeRuleOccurrence(rule, rule.getNextExecutionDate());
                processed++;
                safetyCap++;
            }
        }
        return processed;
    }

    /**
     * Executes a single scheduled occurrence idempotently (BR-15, ADR-04).
     */
    RecurringExecution executeRuleOccurrence(RecurringRule rule, LocalDate scheduledDate) {
        // BR-15: Duplicate prevention check (also backed by DB UNIQUE(recurring_rule_id, scheduled_date))
        if (executionRepository.existsByRecurringRuleIdAndScheduledDate(rule.getId(), scheduledDate)) {
            advanceNextExecutionDate(rule, scheduledDate);
            return executionRepository.findByRecurringRuleIdAndUserIdOrderByScheduledDateDescExecutedAtDesc(rule.getId(), rule.getUserId())
                    .stream()
                    .filter(e -> scheduledDate.equals(e.getScheduledDate()))
                    .findFirst()
                    .orElseThrow();
        }

        RecurringExecution execution = new RecurringExecution();
        execution.setUserId(rule.getUserId());
        execution.setRecurringRuleId(rule.getId());
        execution.setScheduledDate(scheduledDate);
        execution.setExecutedAt(Instant.now());

        try {
            postFinancialEntryInIsolatedTx(rule, scheduledDate);
            execution.setStatus(RecurringExecutionStatus.SUCCESS);
            execution = executionRepository.save(execution);

            auditService.record(rule.getUserId(), "RECURRING_EXECUTION", execution.getId(), "RECURRING_EXECUTE", null, Map.of(
                    "ruleId", rule.getId().toString(),
                    "scheduledDate", scheduledDate.toString(),
                    "amount", rule.getAmount().toPlainString()
            ));
        } catch (DataIntegrityViolationException dup) {
            log.info("Skipping duplicate recurring execution for rule {} on {}", rule.getId(), scheduledDate);
            advanceNextExecutionDate(rule, scheduledDate);
            return execution;
        } catch (Exception ex) {
            // Confirmed ADR-04: Log FAILED, notify user, advance next_execution_date, allow manual retry
            execution.setStatus(RecurringExecutionStatus.FAILED);
            execution.setErrorMessage(ex.getMessage());
            execution = executionRepository.save(execution);

            notificationService.notifyUser(
                    rule.getUserId(),
                    NotificationType.RECURRING_FAILED,
                    "Recurring Transaction Failed",
                    String.format("Scheduled %s (%s %s) on %s failed: %s. You can retry it from Recurring Rules.",
                            rule.getDescription() != null ? rule.getDescription() : rule.getType().name(),
                            rule.getAmount().stripTrailingZeros().toPlainString(),
                            rule.getCurrencyCode(),
                            scheduledDate,
                            ex.getMessage()),
                    "RECURRING_RULE",
                    rule.getId()
            );
        }

        advanceNextExecutionDate(rule, scheduledDate);
        return execution;
    }

    private void postFinancialEntryInIsolatedTx(RecurringRule rule, LocalDate scheduledDate) {
        Runnable action = () -> {
            String desc = rule.getDescription() != null
                    ? rule.getDescription()
                    : "Recurring " + rule.getType().name().toLowerCase();
            if (rule.getType() == RecurringRuleType.TRANSFER) {
                transactionService.createTransfer(rule.getUserId(), new TransactionDtos.CreateTransferRequest(
                        rule.getAccountId(),
                        rule.getDestinationAccountId(),
                        rule.getAmount(),
                        null,
                        scheduledDate.atStartOfDay(),
                        desc
                ));
            } else {
                TransactionType txType = rule.getType() == RecurringRuleType.INCOME
                        ? TransactionType.INCOME
                        : TransactionType.EXPENSE;
                transactionService.createTransaction(rule.getUserId(), new TransactionDtos.CreateTransactionRequest(
                        txType,
                        rule.getAccountId(),
                        rule.getCategoryId(),
                        rule.getAmount(),
                        scheduledDate.atStartOfDay(),
                        desc,
                        null
                ));
            }
        };

        if (requiresNewTemplate != null) {
            requiresNewTemplate.executeWithoutResult(status -> action.run());
        } else {
            action.run();
        }
    }

    private void advanceNextExecutionDate(RecurringRule rule, LocalDate processedDate) {
        LocalDate next = dateCalculator.nextOccurrence(
                processedDate,
                rule.getFrequency(),
                rule.getAnchorDay() != null ? rule.getAnchorDay().intValue() : null
        );
        rule.setNextExecutionDate(next);
        if (rule.getEndDate() != null && next.isAfter(rule.getEndDate())) {
            rule.setStatus(RecurringRuleStatus.COMPLETED);
        }
        ruleRepository.save(rule);
    }

    @Transactional
    public void sendUpcomingReminders(LocalDate today) {
        List<RecurringRule> rules = ruleRepository.findByStatusAndReminderDaysBeforeGreaterThan(
                RecurringRuleStatus.ACTIVE, (short) 0
        );
        for (RecurringRule r : rules) {
            LocalDate reminderDate = r.getNextExecutionDate().minusDays(r.getReminderDaysBefore());
            if (today.equals(reminderDate)) {
                notificationService.notifyUser(
                        r.getUserId(),
                        NotificationType.RECURRING_REMINDER,
                        "Upcoming Recurring Transaction",
                        String.format("%s (%s %s) is scheduled for %s.",
                                r.getDescription() != null ? r.getDescription() : r.getType().name(),
                                r.getAmount().stripTrailingZeros().toPlainString(),
                                r.getCurrencyCode(),
                                r.getNextExecutionDate()),
                        "RECURRING_RULE",
                        r.getId()
                );
            }
        }
    }

    private List<RecurringDtos.RecurringRuleResponse> toResponses(UUID userId, List<RecurringRule> rules) {
        Map<UUID, Account> accounts = accountRepository.findByUserIdOrderByArchivedAscCreatedAtAsc(userId)
                .stream().collect(Collectors.toMap(Account::getId, Function.identity()));
        Map<UUID, Category> categories = categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId)
                .stream().collect(Collectors.toMap(Category::getId, Function.identity()));
        Map<String, Currency> currencies = currencyRepository.findAll()
                .stream().collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));

        return rules.stream().map(r -> {
            Account acct = accounts.get(r.getAccountId());
            Account dest = r.getDestinationAccountId() != null ? accounts.get(r.getDestinationAccountId()) : null;
            Category cat = r.getCategoryId() != null ? categories.get(r.getCategoryId()) : null;
            Currency curr = currencies.get(r.getCurrencyCode());
            int digits = curr != null ? curr.getMinorUnitDigits() : 2;
            String symbol = curr != null ? curr.getSymbol() : r.getCurrencyCode();

            return new RecurringDtos.RecurringRuleResponse(
                    r.getId(),
                    r.getType(),
                    r.getAccountId(),
                    acct != null ? acct.getName() : "Account",
                    r.getDestinationAccountId(),
                    dest != null ? dest.getName() : null,
                    r.getCategoryId(),
                    cat != null ? cat.getName() : null,
                    MoneyMath.formatAmount(r.getAmount(), digits),
                    r.getCurrencyCode(),
                    symbol,
                    r.getDescription(),
                    r.getFrequency(),
                    r.getAnchorDay() != null ? r.getAnchorDay().intValue() : null,
                    r.getStartDate(),
                    r.getEndDate(),
                    r.getNextExecutionDate(),
                    r.getStatus(),
                    r.getReminderDaysBefore(),
                    r.getCreatedAt()
            );
        }).toList();
    }

    private RecurringRule findOwnedRule(UUID userId, UUID ruleId) {
        return ruleRepository.findByIdAndUserId(ruleId, userId)
                .orElseThrow(() -> FinoraException.notFound("recurring-rule-not-found", "Recurring rule not found."));
    }

    private String trimToNull(String val) {
        if (val == null || val.isBlank()) return null;
        return val.trim();
    }
}
