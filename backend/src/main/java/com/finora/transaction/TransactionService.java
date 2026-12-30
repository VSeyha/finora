package com.finora.transaction;

import com.finora.account.Account;
import com.finora.account.AccountRepository;
import com.finora.budget.BudgetService;
import com.finora.category.Category;
import com.finora.category.CategoryRepository;
import com.finora.category.CategoryType;
import com.finora.common.audit.AuditService;
import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import com.finora.user.User;
import com.finora.user.UserRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransferRepository transferRepository;
    private final AccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final CurrencyRepository currencyRepository;
    private final UserRepository userRepository;
    private final ExchangeRateService exchangeRateService;
    private final AccountBalanceEngine balanceEngine;
    private final AuditService auditService;
    private final BudgetService budgetService;

    public TransactionService(
            TransactionRepository transactionRepository,
            TransferRepository transferRepository,
            AccountRepository accountRepository,
            CategoryRepository categoryRepository,
            CurrencyRepository currencyRepository,
            UserRepository userRepository,
            ExchangeRateService exchangeRateService,
            AccountBalanceEngine balanceEngine,
            AuditService auditService,
            BudgetService budgetService
    ) {
        this.transactionRepository = transactionRepository;
        this.transferRepository = transferRepository;
        this.accountRepository = accountRepository;
        this.categoryRepository = categoryRepository;
        this.currencyRepository = currencyRepository;
        this.userRepository = userRepository;
        this.exchangeRateService = exchangeRateService;
        this.balanceEngine = balanceEngine;
        this.auditService = auditService;
        this.budgetService = budgetService;
    }

    @Transactional(readOnly = true)
    public TransactionDtos.PageResponse<TransactionDtos.TransactionResponse> listTransactions(
            UUID userId,
            TransactionDtos.TransactionFilter filter,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        // FR-05-008: Default sort transaction_date DESC, then created_at DESC
        Sort sort = Sort.by(Sort.Order.desc("transactionDate"), Sort.Order.desc("createdAt"));
        PageRequest pageable = PageRequest.of(safePage, safeSize, sort);

        Specification<Transaction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("userId"), userId));
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (filter != null) {
                if (filter.fromDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), filter.fromDate().atStartOfDay()));
                }
                if (filter.toDate() != null) {
                    predicates.add(cb.lessThan(root.get("transactionDate"), filter.toDate().plusDays(1).atStartOfDay()));
                }
                if (filter.accountId() != null) {
                    predicates.add(cb.equal(root.get("accountId"), filter.accountId()));
                }
                if (filter.categoryId() != null) {
                    predicates.add(cb.equal(root.get("categoryId"), filter.categoryId()));
                }
                if (filter.type() != null) {
                    predicates.add(cb.equal(root.get("type"), filter.type()));
                }
                if (filter.minAmount() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), filter.minAmount()));
                }
                if (filter.maxAmount() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("amount"), filter.maxAmount()));
                }
                if (filter.q() != null && !filter.q().isBlank()) {
                    String pattern = "%" + filter.q().trim().toLowerCase() + "%";
                    predicates.add(cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Transaction> result = transactionRepository.findAll(spec, pageable);
        List<Transaction> txs = result.getContent();

        Map<UUID, Account> accounts = accountRepository.findByUserIdOrderByArchivedAscCreatedAtAsc(userId).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        Map<UUID, Category> categories = categoryRepository.findByUserIdOrderByArchivedAscTypeAscNameAsc(userId).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));

        List<TransactionDtos.TransactionResponse> content = txs.stream()
                .map(tx -> toResponse(tx, accounts.get(tx.getAccountId()),
                        tx.getCategoryId() != null ? categories.get(tx.getCategoryId()) : null, currencies))
                .toList();

        return new TransactionDtos.PageResponse<>(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public TransactionDtos.TransactionResponse getTransaction(UUID userId, UUID transactionId) {
        Transaction tx = transactionRepository.findByIdAndUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(() -> FinoraException.notFound("transaction-not-found", "Transaction not found."));
        Account account = accountRepository.findByIdAndUserId(tx.getAccountId(), userId).orElse(null);
        Category category = tx.getCategoryId() != null
                ? categoryRepository.findByIdAndUserId(tx.getCategoryId(), userId).orElse(null)
                : null;
        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        return toResponse(tx, account, category, currencies);
    }

    @Transactional
    public TransactionDtos.TransactionResponse createTransaction(UUID userId, TransactionDtos.CreateTransactionRequest request) {
        if (request.type() != TransactionType.INCOME && request.type() != TransactionType.EXPENSE) {
            throw FinoraException.badRequest("invalid-transaction-type", "Use /api/v1/transfers for transfers.");
        }

        // Lock account row for update (BR-21)
        Account account = accountRepository.findByIdAndUserIdForUpdate(request.accountId(), userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Financial account not found."));
        if (account.isArchived()) {
            throw FinoraException.conflict("account-archived", "Archived accounts cannot receive new transactions.");
        }

        // Validate category ownership & type match (BR-09)
        Category category = categoryRepository.findByIdAndUserId(request.categoryId(), userId)
                .orElseThrow(() -> FinoraException.notFound("category-not-found", "Category not found."));
        if (category.isArchived()) {
            throw FinoraException.conflict("category-archived", "Archived categories cannot be used for new transactions.");
        }
        validateCategoryMatchesType(request.type(), category);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));

        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        int acctDigits = minorDigits(currencies, account.getCurrencyCode());
        int baseDigits = minorDigits(currencies, user.getBaseCurrencyCode());

        BigDecimal scaledAmount = MoneyMath.scaleForStorage(
                MoneyMath.scaleForCurrency(request.amount(), acctDigits)
        );
        BigDecimal fxRate = resolveFxRate(
                account.getCurrencyCode(),
                user.getBaseCurrencyCode(),
                request.transactionDate().toLocalDate(),
                request.exchangeRateToBase()
        );
        BigDecimal baseAmount = MoneyMath.scaleForStorage(MoneyMath.convert(scaledAmount, fxRate, baseDigits));

        // Update account balance atomically
        balanceEngine.apply(account, request.type(), scaledAmount);
        accountRepository.save(account);

        Transaction tx = new Transaction();
        tx.setUserId(userId);
        tx.setAccountId(account.getId());
        tx.setCategoryId(category.getId());
        tx.setType(request.type());
        tx.setAmount(scaledAmount);
        tx.setCurrencyCode(account.getCurrencyCode());
        tx.setBaseCurrencyCode(user.getBaseCurrencyCode());
        tx.setExchangeRateToBase(fxRate);
        tx.setBaseAmount(baseAmount);
        tx.setTransactionDate(request.transactionDate());
        tx.setDescription(trimToNull(request.description()));
        tx = transactionRepository.save(tx);

        auditService.record(userId, "TRANSACTION", tx.getId(), "CREATE", null, snapshotTx(tx));
        if (tx.getType() == TransactionType.EXPENSE && budgetService != null) {
            budgetService.evaluateAlertsForDate(userId, tx.getTransactionDate().toLocalDate());
        }
        return toResponse(tx, account, category, currencies);
    }

    @Transactional
    public TransactionDtos.TransactionResponse updateTransaction(
            UUID userId,
            UUID transactionId,
            TransactionDtos.UpdateTransactionRequest request
    ) {
        Transaction tx = transactionRepository.findByIdAndUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(() -> FinoraException.notFound("transaction-not-found", "Transaction not found."));

        if (tx.getType() != TransactionType.INCOME && tx.getType() != TransactionType.EXPENSE) {
            throw FinoraException.conflict("cannot-edit-system-tx", "Transfers cannot be edited directly; delete and recreate the transfer.");
        }

        Map<String, Object> before = snapshotTx(tx);
        UUID targetAccountId = request.accountId() != null ? request.accountId() : tx.getAccountId();

        // Lock old and new accounts in deterministic UUID order to avoid deadlocks (BR-21)
        Account oldAccount;
        Account newAccount;
        if (targetAccountId.equals(tx.getAccountId())) {
            oldAccount = accountRepository.findByIdAndUserIdForUpdate(tx.getAccountId(), userId)
                    .orElseThrow(() -> FinoraException.notFound("account-not-found", "Financial account not found."));
            newAccount = oldAccount;
        } else {
            List<Account> locked = lockTwoAccountsDeterministically(userId, tx.getAccountId(), targetAccountId);
            oldAccount = locked.get(0);
            newAccount = locked.get(1);
            if (newAccount.isArchived()) {
                throw FinoraException.conflict("account-archived", "Archived accounts cannot receive transactions.");
            }
        }

        UUID targetCategoryId = request.categoryId() != null ? request.categoryId() : tx.getCategoryId();
        Category category = categoryRepository.findByIdAndUserId(targetCategoryId, userId)
                .orElseThrow(() -> FinoraException.notFound("category-not-found", "Category not found."));
        validateCategoryMatchesType(tx.getType(), category);

        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        int acctDigits = minorDigits(currencies, newAccount.getCurrencyCode());
        int baseDigits = minorDigits(currencies, tx.getBaseCurrencyCode());

        BigDecimal newAmount = request.amount() != null
                ? MoneyMath.scaleForStorage(MoneyMath.scaleForCurrency(request.amount(), acctDigits))
                : tx.getAmount();
        LocalDateTime newDate = request.transactionDate() != null ? request.transactionDate() : tx.getTransactionDate();

        // Reverse old effect, apply new effect
        balanceEngine.reverse(oldAccount, tx.getType(), tx.getAmount());
        balanceEngine.apply(newAccount, tx.getType(), newAmount);
        accountRepository.save(oldAccount);
        if (!newAccount.getId().equals(oldAccount.getId())) {
            accountRepository.save(newAccount);
        }

        BigDecimal fxRate = newAccount.getCurrencyCode().equals(tx.getCurrencyCode())
                ? tx.getExchangeRateToBase()
                : resolveFxRate(newAccount.getCurrencyCode(), tx.getBaseCurrencyCode(), newDate.toLocalDate(), null);
        BigDecimal newBaseAmount = MoneyMath.scaleForStorage(MoneyMath.convert(newAmount, fxRate, baseDigits));

        tx.setAccountId(newAccount.getId());
        tx.setCategoryId(category.getId());
        tx.setAmount(newAmount);
        tx.setCurrencyCode(newAccount.getCurrencyCode());
        tx.setExchangeRateToBase(fxRate);
        tx.setBaseAmount(newBaseAmount);
        tx.setTransactionDate(newDate);
        if (request.description() != null) {
            tx.setDescription(trimToNull(request.description()));
        }
        tx = transactionRepository.save(tx);

        auditService.record(userId, "TRANSACTION", tx.getId(), "UPDATE", before, snapshotTx(tx));
        if (tx.getType() == TransactionType.EXPENSE && budgetService != null) {
            budgetService.evaluateAlertsForDate(userId, tx.getTransactionDate().toLocalDate());
        }
        return toResponse(tx, newAccount, category, currencies);
    }

    @Transactional
    public void deleteTransaction(UUID userId, UUID transactionId) {
        Transaction tx = transactionRepository.findByIdAndUserIdAndDeletedAtIsNull(transactionId, userId)
                .orElseThrow(() -> FinoraException.notFound("transaction-not-found", "Transaction not found."));

        if (tx.getTransferId() != null) {
            deleteTransfer(userId, tx.getTransferId());
            return;
        }

        Map<String, Object> before = snapshotTx(tx);
        Account account = accountRepository.findByIdAndUserIdForUpdate(tx.getAccountId(), userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Financial account not found."));

        balanceEngine.reverse(account, tx.getType(), tx.getAmount());
        accountRepository.save(account);

        tx.setDeletedAt(Instant.now());
        transactionRepository.save(tx);

        auditService.record(userId, "TRANSACTION", tx.getId(), "DELETE", before, null);
    }

    @Transactional
    public TransactionDtos.TransferResponse createTransfer(UUID userId, TransactionDtos.CreateTransferRequest request) {
        if (request.sourceAccountId().equals(request.destinationAccountId())) {
            throw FinoraException.badRequest("same-account-transfer", "Source and destination accounts must be different.");
        }

        // Lock both accounts in deterministic UUID order (BR-05, BR-21)
        List<Account> locked = lockTwoAccountsDeterministically(userId, request.sourceAccountId(), request.destinationAccountId());
        Account source = locked.get(0);
        Account dest = locked.get(1);

        if (source.isArchived() || dest.isArchived()) {
            throw FinoraException.conflict("account-archived", "Both source and destination accounts must be active.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));

        int srcDigits = minorDigits(currencies, source.getCurrencyCode());
        int dstDigits = minorDigits(currencies, dest.getCurrencyCode());
        int baseDigits = minorDigits(currencies, user.getBaseCurrencyCode());

        BigDecimal sourceAmount = MoneyMath.scaleForStorage(MoneyMath.scaleForCurrency(request.amount(), srcDigits));
        BigDecimal rate = resolveFxRate(source.getCurrencyCode(), dest.getCurrencyCode(), request.transferDate().toLocalDate(), request.exchangeRate());
        BigDecimal destAmount = MoneyMath.scaleForStorage(MoneyMath.convert(sourceAmount, rate, dstDigits));

        // Atomic balance mutation
        balanceEngine.apply(source, TransactionType.TRANSFER_OUT, sourceAmount);
        balanceEngine.apply(dest, TransactionType.TRANSFER_IN, destAmount);
        accountRepository.save(source);
        accountRepository.save(dest);

        Transfer transfer = new Transfer();
        transfer.setUserId(userId);
        transfer.setSourceAccountId(source.getId());
        transfer.setDestinationAccountId(dest.getId());
        transfer.setSourceAmount(sourceAmount);
        transfer.setSourceCurrencyCode(source.getCurrencyCode());
        transfer.setDestinationAmount(destAmount);
        transfer.setDestinationCurrencyCode(dest.getCurrencyCode());
        transfer.setExchangeRate(rate);
        transfer.setTransferDate(request.transferDate());
        transfer.setDescription(trimToNull(request.description()));
        transfer = transferRepository.save(transfer);

        String baseCode = user.getBaseCurrencyCode();
        BigDecimal srcToBase = resolveFxRate(source.getCurrencyCode(), baseCode, request.transferDate().toLocalDate(), null);
        BigDecimal dstToBase = resolveFxRate(dest.getCurrencyCode(), baseCode, request.transferDate().toLocalDate(), null);

        String desc = transfer.getDescription() != null
                ? transfer.getDescription()
                : source.getName() + " → " + dest.getName();

        Transaction outTx = new Transaction();
        outTx.setUserId(userId);
        outTx.setAccountId(source.getId());
        outTx.setTransferId(transfer.getId());
        outTx.setType(TransactionType.TRANSFER_OUT);
        outTx.setAmount(sourceAmount);
        outTx.setCurrencyCode(source.getCurrencyCode());
        outTx.setBaseCurrencyCode(baseCode);
        outTx.setExchangeRateToBase(srcToBase);
        outTx.setBaseAmount(MoneyMath.scaleForStorage(MoneyMath.convert(sourceAmount, srcToBase, baseDigits)));
        outTx.setTransactionDate(request.transferDate());
        outTx.setDescription(desc);

        Transaction inTx = new Transaction();
        inTx.setUserId(userId);
        inTx.setAccountId(dest.getId());
        inTx.setTransferId(transfer.getId());
        inTx.setType(TransactionType.TRANSFER_IN);
        inTx.setAmount(destAmount);
        inTx.setCurrencyCode(dest.getCurrencyCode());
        inTx.setBaseCurrencyCode(baseCode);
        inTx.setExchangeRateToBase(dstToBase);
        inTx.setBaseAmount(MoneyMath.scaleForStorage(MoneyMath.convert(destAmount, dstToBase, baseDigits)));
        inTx.setTransactionDate(request.transferDate());
        inTx.setDescription(desc);

        transactionRepository.saveAll(List.of(outTx, inTx));

        auditService.record(userId, "TRANSFER", transfer.getId(), "TRANSFER", null, Map.of(
                "sourceAccountId", source.getId().toString(),
                "destinationAccountId", dest.getId().toString(),
                "sourceAmount", sourceAmount.toPlainString(),
                "destinationAmount", destAmount.toPlainString(),
                "exchangeRate", rate.toPlainString()
        ));

        return new TransactionDtos.TransferResponse(
                transfer.getId(),
                source.getId(),
                source.getName(),
                dest.getId(),
                dest.getName(),
                MoneyMath.formatAmount(sourceAmount, srcDigits),
                source.getCurrencyCode(),
                MoneyMath.formatAmount(destAmount, dstDigits),
                dest.getCurrencyCode(),
                rate.toPlainString(),
                transfer.getTransferDate(),
                transfer.getDescription(),
                transfer.getCreatedAt()
        );
    }

    @Transactional
    public void deleteTransfer(UUID userId, UUID transferId) {
        Transfer transfer = transferRepository.findByIdAndUserIdAndDeletedAtIsNull(transferId, userId)
                .orElseThrow(() -> FinoraException.notFound("transfer-not-found", "Transfer not found."));

        List<Account> locked = lockTwoAccountsDeterministically(userId, transfer.getSourceAccountId(), transfer.getDestinationAccountId());
        Account source = locked.get(0);
        Account dest = locked.get(1);

        balanceEngine.reverse(source, TransactionType.TRANSFER_OUT, transfer.getSourceAmount());
        balanceEngine.reverse(dest, TransactionType.TRANSFER_IN, transfer.getDestinationAmount());
        accountRepository.save(source);
        accountRepository.save(dest);

        Instant now = Instant.now();
        transfer.setDeletedAt(now);
        transferRepository.save(transfer);

        List<Transaction> legs = transactionRepository.findByTransferIdAndUserIdAndDeletedAtIsNull(transferId, userId);
        for (Transaction leg : legs) {
            leg.setDeletedAt(now);
        }
        transactionRepository.saveAll(legs);

        auditService.record(userId, "TRANSFER", transfer.getId(), "DELETE", Map.of(
                "sourceAmount", transfer.getSourceAmount().toPlainString(),
                "destinationAmount", transfer.getDestinationAmount().toPlainString()
        ), null);
    }

    private List<Account> lockTwoAccountsDeterministically(UUID userId, UUID firstRequested, UUID secondRequested) {
        boolean firstIsSmaller = firstRequested.compareTo(secondRequested) < 0;
        UUID lock1 = firstIsSmaller ? firstRequested : secondRequested;
        UUID lock2 = firstIsSmaller ? secondRequested : firstRequested;

        Account a1 = accountRepository.findByIdAndUserIdForUpdate(lock1, userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Financial account not found."));
        Account a2 = accountRepository.findByIdAndUserIdForUpdate(lock2, userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Financial account not found."));

        return firstIsSmaller ? List.of(a1, a2) : List.of(a2, a1);
    }

    private void validateCategoryMatchesType(TransactionType txType, Category category) {
        if (txType == TransactionType.INCOME && category.getType() != CategoryType.INCOME) {
            throw FinoraException.badRequest("category-type-mismatch", "Income transactions require an INCOME category.");
        }
        if (txType == TransactionType.EXPENSE && category.getType() != CategoryType.EXPENSE) {
            throw FinoraException.badRequest("category-type-mismatch", "Expense transactions require an EXPENSE category.");
        }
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

    private TransactionDtos.TransactionResponse toResponse(
            Transaction tx,
            Account account,
            Category category,
            Map<String, Currency> currencies
    ) {
        Currency acctCurr = currencies.get(tx.getCurrencyCode());
        int acctDigits = acctCurr != null ? acctCurr.getMinorUnitDigits() : 2;
        String acctSymbol = acctCurr != null ? acctCurr.getSymbol() : tx.getCurrencyCode();
        int baseDigits = minorDigits(currencies, tx.getBaseCurrencyCode());

        return new TransactionDtos.TransactionResponse(
                tx.getId(),
                tx.getType(),
                tx.getAccountId(),
                account != null ? account.getName() : "Account",
                tx.getCategoryId(),
                category != null ? category.getName() : null,
                category != null ? category.getColor() : null,
                tx.getTransferId(),
                MoneyMath.formatAmount(tx.getAmount(), acctDigits),
                tx.getCurrencyCode(),
                acctSymbol,
                MoneyMath.formatAmount(tx.getBaseAmount(), baseDigits),
                tx.getBaseCurrencyCode(),
                tx.getExchangeRateToBase().toPlainString(),
                tx.getTransactionDate(),
                tx.getDescription(),
                tx.getCreatedAt()
        );
    }

    private Map<String, Object> snapshotTx(Transaction tx) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("accountId", tx.getAccountId().toString());
        if (tx.getCategoryId() != null) m.put("categoryId", tx.getCategoryId().toString());
        m.put("type", tx.getType().name());
        m.put("amount", tx.getAmount().toPlainString());
        m.put("currencyCode", tx.getCurrencyCode());
        m.put("transactionDate", tx.getTransactionDate().toString());
        if (tx.getDescription() != null) m.put("description", tx.getDescription());
        return m;
    }

    private String trimToNull(String val) {
        if (val == null || val.isBlank()) return null;
        return val.trim();
    }
}
