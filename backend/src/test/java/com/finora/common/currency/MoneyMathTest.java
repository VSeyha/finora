package com.finora.common.currency;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyMathTest {

    @Test
    void formatsCurrencyAccordingToIsoMinorUnits() {
        assertThat(MoneyMath.formatAmount(new BigDecimal("125.5"), 2)).isEqualTo("125.50");
        assertThat(MoneyMath.formatAmount(new BigDecimal("1500.6"), 0)).isEqualTo("1501"); // 0 decimals HALF_UP
        assertThat(MoneyMath.formatAmount(new BigDecimal("10.005"), 2)).isEqualTo("10.01"); // HALF_UP
    }

    @Test
    void convertsCrossCurrencyWithHalfUpRounding() {
        // 405,000 KHR -> USD at 1/4050 = 0.00024691 -> 100.00 USD
        BigDecimal usd = MoneyMath.convert(
                new BigDecimal("405000.00"),
                new BigDecimal("0.00024691"),
                2
        );
        assertThat(usd).isEqualByComparingTo("100.00");

        // 100 USD -> KHR at 4050.00 -> 405000.00 KHR (2 decimals)
        BigDecimal khr = MoneyMath.convert(
                new BigDecimal("100.00"),
                new BigDecimal("4050.00"),
                2
        );
        assertThat(khr).isEqualByComparingTo("405000.00");
    }
}
