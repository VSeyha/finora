package com.finora.account;

public enum AccountType {
    CASH,
    BANK,
    EWALLET,
    CREDIT_CARD;

    public boolean isLiability() {
        return this == CREDIT_CARD;
    }
}
