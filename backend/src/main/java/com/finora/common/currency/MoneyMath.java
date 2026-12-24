package com.finora.common.currency;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Central monetary calculation utility enforcing SRS §9:
 * - BigDecimal only (never float/double)
 * - ISO 4217 currency minor-unit precision
 * - Consistent HALF_UP rounding on final amounts
 */
public final class MoneyMath {

    public static final int INTERNAL_SCALE = 4;
    public static final int RATE_SCALE = 8;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private MoneyMath() {}

    public static BigDecimal scaleForStorage(BigDecimal amount) {
        return amount.setScale(INTERNAL_SCALE, ROUNDING);
    }

    public static BigDecimal scaleForCurrency(BigDecimal amount, int minorUnitDigits) {
        return amount.setScale(minorUnitDigits, ROUNDING);
    }

    public static String formatAmount(BigDecimal amount, int minorUnitDigits) {
        if (amount == null) return BigDecimal.ZERO.setScale(minorUnitDigits, ROUNDING).toPlainString();
        return amount.setScale(minorUnitDigits, ROUNDING).toPlainString();
    }

    public static BigDecimal convert(BigDecimal amount, BigDecimal exchangeRate, int targetMinorUnitDigits) {
        if (amount == null || exchangeRate == null) {
            throw new IllegalArgumentException("Amount and exchangeRate must not be null");
        }
        return amount.multiply(exchangeRate).setScale(targetMinorUnitDigits, ROUNDING);
    }
}
