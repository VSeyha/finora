package com.finora.tools;

import com.finora.common.error.FinoraException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoanCalculatorServiceTest {

    private final LoanCalculatorService service = new LoanCalculatorService();

    @Test
    void calculatesStandardReducingBalanceLoanWithDownPayment() {
        // $25,000 asset - $5,000 (20%) down = $20,000 loan at 6% APR for 60 months -> ~$386.66/mo
        var res = service.calculate(new LoanCalculatorService.LoanCalculationRequest(
                new BigDecimal("25000.00"),
                new BigDecimal("5000.00"),
                new BigDecimal("6.0"),
                60,
                LoanCalculatorService.InterestMethod.REDUCING_BALANCE,
                BigDecimal.ZERO,
                2
        ));

        assertThat(res.downPaymentPercent()).isEqualTo("20.0");
        assertThat(res.loanPrincipal()).isEqualTo("20000.00");
        assertThat(res.monthlyPayment()).isEqualTo("386.66");
        assertThat(res.actualMonths()).isEqualTo(60);
        assertThat(res.schedule()).hasSize(60);
        assertThat(res.schedule().getLast().remainingBalance()).isEqualTo("0.00");
    }

    @Test
    void calculatesFlatRateAndZeroPercentInstallmentLoans() {
        // $10,000 principal at 8% flat for 24 months -> interest = $1,600 -> monthly = $483.33
        var flat = service.calculate(new LoanCalculatorService.LoanCalculationRequest(
                new BigDecimal("12000.00"),
                new BigDecimal("2000.00"),
                new BigDecimal("8.0"),
                24,
                LoanCalculatorService.InterestMethod.FLAT_RATE,
                BigDecimal.ZERO,
                2
        ));
        assertThat(flat.loanPrincipal()).isEqualTo("10000.00");
        assertThat(flat.totalInterest()).isEqualTo("1600.08"); // 66.67 * 24

        // 0% APR installment loan
        var zero = service.calculate(new LoanCalculatorService.LoanCalculationRequest(
                new BigDecimal("1200.00"),
                new BigDecimal("200.00"),
                BigDecimal.ZERO,
                10,
                LoanCalculatorService.InterestMethod.REDUCING_BALANCE,
                BigDecimal.ZERO,
                2
        ));
        assertThat(zero.monthlyPayment()).isEqualTo("100.00");
        assertThat(zero.totalInterest()).isEqualTo("0.00");
    }

    @Test
    void rejectsDownPaymentExceedingAssetPrice() {
        assertThatThrownBy(() -> service.calculate(new LoanCalculatorService.LoanCalculationRequest(
                new BigDecimal("10000.00"),
                new BigDecimal("12000.00"),
                new BigDecimal("5.0"),
                36,
                LoanCalculatorService.InterestMethod.REDUCING_BALANCE,
                BigDecimal.ZERO,
                2
        )))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
