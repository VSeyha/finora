package com.finora.common.currency;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyMathTest {

    @Test
    void formatsCurrencyAccordingToIsoMinorUnits() {
        assertThat(MoneyMath.formatAmount(new BigDecimal("125.5"), 2)).isEqualTo("125.50");
        assertThat(MoneyMath.formatAmount(new BigDecimal("1500.6"), 0)).isEqualTo("1501"); // JPY 0 decimals HALF_UP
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

        // 100 USD -> JPY at 152.35 -> 15235 JPY (0 decimals)
        BigDecimal jpy = MoneyMath.convert(
                new BigDecimal("100.00"),
                new BigDecimal("152.35"),
                0
        );
        assertThat(jpy).isEqualByComparingTo("15235");
    }
}
