package com.finora.transaction;

import com.finora.account.Account;
import com.finora.account.AccountType;
import com.finora.common.error.FinoraException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountBalanceEngineTest {

    private final AccountBalanceEngine engine = new AccountBalanceEngine();

    @Test
    void assetAccountHandlesIncomeExpenseAndExactReversal() {
        Account bank = new Account();
        bank.setName("ABA Bank");
        bank.setType(AccountType.BANK);
        bank.setCurrentBalance(new BigDecimal("100.0000"));
        bank.setAllowOverdraft(false);

        engine.apply(bank, TransactionType.INCOME, new BigDecimal("250.50"));
        assertThat(bank.getCurrentBalance()).isEqualByComparingTo("350.5000");

        engine.apply(bank, TransactionType.EXPENSE, new BigDecimal("50.25"));
        assertThat(bank.getCurrentBalance()).isEqualByComparingTo("300.2500");

        engine.reverse(bank, TransactionType.EXPENSE, new BigDecimal("50.25"));
        assertThat(bank.getCurrentBalance()).isEqualByComparingTo("350.5000");
    }

    @Test
    void assetAccountBlocksInsufficientFundsUnlessOverdraftEnabled() {
        Account cash = new Account();
        cash.setName("Cash Wallet");
        cash.setType(AccountType.CASH);
        cash.setCurrentBalance(new BigDecimal("40.0000"));
        cash.setAllowOverdraft(false);

        assertThatThrownBy(() -> engine.apply(cash, TransactionType.EXPENSE, new BigDecimal("50.00")))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        cash.setAllowOverdraft(true);
        engine.apply(cash, TransactionType.EXPENSE, new BigDecimal("50.00"));
        assertThat(cash.getCurrentBalance()).isEqualByComparingTo("-10.0000");
    }

    @Test
    void creditCardIncreasesDebtOnExpenseAndEnforcesCreditLimit() {
        Account card = new Account();
        card.setName("Visa Platinum");
        card.setType(AccountType.CREDIT_CARD);
        card.setCurrentBalance(new BigDecimal("200.0000"));
        card.setCreditLimit(new BigDecimal("500.0000"));

        engine.apply(card, TransactionType.EXPENSE, new BigDecimal("150.00"));
        assertThat(card.getCurrentBalance()).isEqualByComparingTo("350.0000");

        // Exceeds $500 credit limit
        assertThatThrownBy(() -> engine.apply(card, TransactionType.EXPENSE, new BigDecimal("200.00")))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        // Payment (TRANSFER_IN) reduces owed debt
        engine.apply(card, TransactionType.TRANSFER_IN, new BigDecimal("100.00"));
        assertThat(card.getCurrentBalance()).isEqualByComparingTo("250.0000");
    }
}
