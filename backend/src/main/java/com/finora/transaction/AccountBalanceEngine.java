package com.finora.transaction;

import com.finora.account.Account;
import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Liability-aware account balance engine enforcing BR-02, BR-03, BR-04, and overdraft/credit-limit rules.
 */
@Component
public class AccountBalanceEngine {

    public void apply(Account account, TransactionType type, BigDecimal amount) {
        validatePositive(amount);
        BigDecimal scaled = MoneyMath.scaleForStorage(amount);

        if (account.getType().isLiability()) {
            // CREDIT_CARD: currentBalance = positive debt owed
            switch (type) {
                case EXPENSE, TRANSFER_OUT, SAVINGS_CONTRIBUTION -> {
                    BigDecimal nextDebt = account.getCurrentBalance().add(scaled);
                    if (account.getCreditLimit() != null && nextDebt.compareTo(account.getCreditLimit()) > 0) {
                        throw new FinoraException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "credit-limit-exceeded",
                                "Transaction exceeds credit limit on '" + account.getName() + "'."
                        );
                    }
                    account.setCurrentBalance(nextDebt);
                }
                case INCOME, TRANSFER_IN -> account.setCurrentBalance(account.getCurrentBalance().subtract(scaled));
            }
        } else {
            // Asset accounts: CASH, BANK, EWALLET
            switch (type) {
                case INCOME, TRANSFER_IN -> account.setCurrentBalance(account.getCurrentBalance().add(scaled));
                case EXPENSE, TRANSFER_OUT, SAVINGS_CONTRIBUTION -> {
                    BigDecimal nextBalance = account.getCurrentBalance().subtract(scaled);
                    if (!account.isAllowOverdraft() && nextBalance.signum() < 0) {
                        throw new FinoraException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "insufficient-funds",
                                "Insufficient funds in '" + account.getName() + "'."
                        );
                    }
                    account.setCurrentBalance(nextBalance);
                }
            }
        }
    }

    public void reverse(Account account, TransactionType type, BigDecimal amount) {
        validatePositive(amount);
        BigDecimal scaled = MoneyMath.scaleForStorage(amount);

        if (account.getType().isLiability()) {
            switch (type) {
                case EXPENSE, TRANSFER_OUT, SAVINGS_CONTRIBUTION ->
                        account.setCurrentBalance(account.getCurrentBalance().subtract(scaled));
                case INCOME, TRANSFER_IN ->
                        account.setCurrentBalance(account.getCurrentBalance().add(scaled));
            }
        } else {
            switch (type) {
                case INCOME, TRANSFER_IN ->
                        account.setCurrentBalance(account.getCurrentBalance().subtract(scaled));
                case EXPENSE, TRANSFER_OUT, SAVINGS_CONTRIBUTION ->
                        account.setCurrentBalance(account.getCurrentBalance().add(scaled));
            }
        }
    }

    private void validatePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw FinoraException.badRequest("invalid-amount", "Transaction amount must be greater than zero.");
        }
    }
}
