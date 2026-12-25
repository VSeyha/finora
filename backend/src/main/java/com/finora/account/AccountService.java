package com.finora.account;

import com.finora.common.currency.Currency;
import com.finora.common.currency.CurrencyRepository;
import com.finora.common.currency.ExchangeRateService;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import com.finora.savings.SavingsGoal;
import com.finora.savings.SavingsGoalRepository;
import com.finora.savings.SavingsGoalStatus;
import com.finora.user.User;
import com.finora.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final CurrencyRepository currencyRepository;
    private final UserRepository userRepository;
    private final ExchangeRateService exchangeRateService;
    private final SavingsGoalRepository savingsGoalRepository;

    public AccountService(
            AccountRepository accountRepository,
            CurrencyRepository currencyRepository,
            UserRepository userRepository,
            ExchangeRateService exchangeRateService,
            SavingsGoalRepository savingsGoalRepository
    ) {
        this.accountRepository = accountRepository;
        this.currencyRepository = currencyRepository;
        this.userRepository = userRepository;
        this.exchangeRateService = exchangeRateService;
        this.savingsGoalRepository = savingsGoalRepository;
    }

    @Transactional(readOnly = true)
    public AccountDtos.AccountsOverviewResponse listAccounts(UUID userId, boolean includeArchived) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        String baseCode = user.getBaseCurrencyCode();

        Map<String, Currency> currencies = currencyRepository.findAll().stream()
                .collect(Collectors.toMap(c -> c.getCode().trim(), Function.identity()));
        Currency baseCurrency = currencies.get(baseCode);
        int baseDigits = baseCurrency != null ? baseCurrency.getMinorUnitDigits() : 2;
        String baseSymbol = baseCurrency != null ? baseCurrency.getSymbol() : "$";

        List<Account> accounts = includeArchived
                ? accountRepository.findByUserIdOrderByArchivedAscCreatedAtAsc(userId)
                : accountRepository.findByUserIdAndArchivedFalseOrderByCreatedAtAsc(userId);

        BigDecimal totalAssets = BigDecimal.ZERO;
        BigDecimal totalLiabilities = BigDecimal.ZERO;
        LocalDate today = LocalDate.now();
        Map<String, BigDecimal> rateCache = new java.util.HashMap<>();

        List<AccountDtos.AccountResponse> responses = new java.util.ArrayList<>(accounts.size());
        for (Account account : accounts) {
            String acctCode = account.getCurrencyCode();
            Currency acctCurrency = currencies.get(acctCode);
            int acctDigits = acctCurrency != null ? acctCurrency.getMinorUnitDigits() : 2;
            String acctSymbol = acctCurrency != null ? acctCurrency.getSymbol() : acctCode;

            BigDecimal rate = rateCache.computeIfAbsent(
                    acctCode,
                    code -> exchangeRateService.getRate(code, baseCode, today).rate()
            );
            BigDecimal balanceInBase = MoneyMath.convert(account.getCurrentBalance(), rate, baseDigits);

            // Active accounts contribute to Assets / Liabilities / Net Worth
            if (!account.isArchived()) {
                if (account.getType().isLiability()) {
                    totalLiabilities = totalLiabilities.add(balanceInBase);
                } else {
                    totalAssets = totalAssets.add(balanceInBase);
                }
            }

            responses.add(new AccountDtos.AccountResponse(
                    account.getId(),
                    account.getName(),
                    account.getType(),
                    account.getType().isLiability(),
                    acctCode,
                    acctSymbol,
                    MoneyMath.formatAmount(account.getOpeningBalance(), acctDigits),
                    MoneyMath.formatAmount(account.getCurrentBalance(), acctDigits),
                    baseCode,
                    MoneyMath.formatAmount(balanceInBase, baseDigits),
                    account.isAllowOverdraft(),
                    account.getCreditLimit() != null ? MoneyMath.formatAmount(account.getCreditLimit(), acctDigits) : null,
                    account.isArchived(),
                    account.getArchivedAt(),
                    account.getCreatedAt()
            ));
        }

        // ADR-03 / BR-13: Include allocated savings goal buckets in Net Worth (no double counting)
        BigDecimal totalSavings = BigDecimal.ZERO;
        if (savingsGoalRepository != null) {
            List<SavingsGoal> goals = savingsGoalRepository.findByUserIdAndStatusIn(
                    userId, List.of(SavingsGoalStatus.ACTIVE, SavingsGoalStatus.COMPLETED)
            );
            for (SavingsGoal g : goals) {
                BigDecimal gRate = rateCache.computeIfAbsent(
                        g.getCurrencyCode(),
                        code -> exchangeRateService.getRate(code, baseCode, today).rate()
                );
                totalSavings = totalSavings.add(MoneyMath.convert(g.getCurrentAmount(), gRate, baseDigits));
            }
        }

        // BR-04 & ADR-03: Net Worth = Total Assets + Savings Buckets - Total Credit Card Liabilities
        BigDecimal netWorth = totalAssets.add(totalSavings).subtract(totalLiabilities);

        return new AccountDtos.AccountsOverviewResponse(
                baseCode,
                baseSymbol,
                MoneyMath.formatAmount(totalAssets, baseDigits),
                MoneyMath.formatAmount(totalLiabilities, baseDigits),
                MoneyMath.formatAmount(netWorth, baseDigits),
                responses
        );
    }

    @Transactional(readOnly = true)
    public AccountDtos.AccountResponse getAccount(UUID userId, UUID accountId) {
        Account account = findOwnedAccount(userId, accountId);
        return toResponse(userId, account);
    }

    @Transactional
    public AccountDtos.AccountResponse createAccount(UUID userId, AccountDtos.CreateAccountRequest request) {
        String code = request.currencyCode().trim().toUpperCase();
        Currency currency = currencyRepository.findById(code)
                .filter(Currency::isActive)
                .orElseThrow(() -> FinoraException.badRequest("invalid-currency", "Unsupported currency: " + code));

        BigDecimal opening = MoneyMath.scaleForStorage(
                MoneyMath.scaleForCurrency(request.openingBalance(), currency.getMinorUnitDigits())
        );

        Account account = new Account();
        account.setUserId(userId);
        account.setName(request.name().trim());
        account.setType(request.type());
        account.setCurrencyCode(code);
        account.setOpeningBalance(opening);
        account.setCurrentBalance(opening);
        account.setAllowOverdraft(Boolean.TRUE.equals(request.allowOverdraft()));

        if (request.type() == AccountType.CREDIT_CARD && request.creditLimit() != null) {
            BigDecimal limit = MoneyMath.scaleForStorage(
                    MoneyMath.scaleForCurrency(request.creditLimit(), currency.getMinorUnitDigits())
            );
            account.setCreditLimit(limit);
        }

        Account saved = accountRepository.save(account);
        return toResponse(userId, saved);
    }

    @Transactional
    public AccountDtos.AccountResponse updateAccount(UUID userId, UUID accountId, AccountDtos.UpdateAccountRequest request) {
        Account account = findOwnedAccount(userId, accountId);

        if (request.name() != null && !request.name().isBlank()) {
            account.setName(request.name().trim());
        }

        if (request.currencyCode() != null && !request.currencyCode().isBlank()) {
            String newCode = request.currencyCode().trim().toUpperCase();
            if (!newCode.equals(account.getCurrencyCode())) {
                // FR-03-002 / BR-06: Prohibit currency change once financial activity exists
                if (accountRepository.hasAnyTransactions(account.getId())) {
                    throw FinoraException.conflict(
                            "account-currency-locked",
                            "Account currency cannot be changed after financial transactions exist."
                    );
                }
                if (!currencyRepository.existsByCodeAndActiveTrue(newCode)) {
                    throw FinoraException.badRequest("invalid-currency", "Unsupported currency: " + newCode);
                }
                account.setCurrencyCode(newCode);
            }
        }

        if (request.allowOverdraft() != null) {
            account.setAllowOverdraft(request.allowOverdraft());
        }

        if (request.creditLimit() != null && account.getType() == AccountType.CREDIT_CARD) {
            account.setCreditLimit(MoneyMath.scaleForStorage(request.creditLimit()));
        }

        return toResponse(userId, accountRepository.save(account));
    }

    @Transactional
    public AccountDtos.AccountResponse archiveAccount(UUID userId, UUID accountId) {
        Account account = findOwnedAccount(userId, accountId);
        if (!account.isArchived()) {
            account.setArchived(true);
            account.setArchivedAt(Instant.now());
            account = accountRepository.save(account);
        }
        return toResponse(userId, account);
    }

    @Transactional
    public void deleteAccount(UUID userId, UUID accountId) {
        Account account = findOwnedAccount(userId, accountId);
        // FR-03-004 / BR-10: Cannot permanently delete while referenced by financial records
        if (accountRepository.hasAnyTransactions(account.getId())) {
            throw FinoraException.conflict(
                    "account-has-transactions",
                    "Accounts with existing transactions cannot be permanently deleted. Archive the account instead."
            );
        }
        accountRepository.delete(account);
    }

    private Account findOwnedAccount(UUID userId, UUID accountId) {
        return accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> FinoraException.notFound("account-not-found", "Financial account not found."));
    }

    private AccountDtos.AccountResponse toResponse(UUID userId, Account account) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> FinoraException.notFound("user-not-found", "User account not found."));
        String baseCode = user.getBaseCurrencyCode();
        Currency baseCurrency = currencyRepository.findById(baseCode).orElse(null);
        Currency acctCurrency = currencyRepository.findById(account.getCurrencyCode()).orElse(null);

        int baseDigits = baseCurrency != null ? baseCurrency.getMinorUnitDigits() : 2;
        int acctDigits = acctCurrency != null ? acctCurrency.getMinorUnitDigits() : 2;
        String acctSymbol = acctCurrency != null ? acctCurrency.getSymbol() : account.getCurrencyCode();

        BigDecimal rate = exchangeRateService.getRate(account.getCurrencyCode(), baseCode, LocalDate.now()).rate();
        BigDecimal balanceInBase = MoneyMath.convert(account.getCurrentBalance(), rate, baseDigits);

        return new AccountDtos.AccountResponse(
                account.getId(),
                account.getName(),
                account.getType(),
                account.getType().isLiability(),
                account.getCurrencyCode(),
                acctSymbol,
                MoneyMath.formatAmount(account.getOpeningBalance(), acctDigits),
                MoneyMath.formatAmount(account.getCurrentBalance(), acctDigits),
                baseCode,
                MoneyMath.formatAmount(balanceInBase, baseDigits),
                account.isAllowOverdraft(),
                account.getCreditLimit() != null ? MoneyMath.formatAmount(account.getCreditLimit(), acctDigits) : null,
                account.isArchived(),
                account.getArchivedAt(),
                account.getCreatedAt()
        );
    }
}
