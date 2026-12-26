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

    @Test
    void assessesHealthyIncomeWhereSafeDtiLimitsBorrowingBelowBankMax() {
        // Income $2,000, debts $100, expenses $900, buffer 15% ($300)
        // Net surplus = $1,000. Safe DTI cap = 30%*2000 - 100 = $500; cash flow cap = 1000 - 300 = $700 -> safe = $500/mo
        // Bank max = 40%*2000 - 100 = $700/mo
        var res = service.assessAffordability(new LoanCalculatorService.LoanAffordabilityRequest(
                new BigDecimal("2000.00"),
                new BigDecimal("100.00"),
                new BigDecimal("900.00"),
                new BigDecimal("6.0"),
                60,
                LoanCalculatorService.InterestMethod.REDUCING_BALANCE,
                new BigDecimal("15.0"),
                new BigDecimal("5000.00"),
                new BigDecimal("20000.00"),
                2
        ));

        assertThat(res.limitingFactor()).isEqualTo(LoanCalculatorService.LimitingFactor.SAFE_DTI_LIMIT);
        assertThat(res.bankMaxCausesDeficit()).isFalse();
        assertThat(new BigDecimal(res.recommended().monthlyPayment())).isLessThanOrEqualTo(new BigDecimal("500.00"));
        assertThat(new BigDecimal(res.recommended().loanAmount())).isGreaterThan(new BigDecimal("25000.00"));
        assertThat(new BigDecimal(res.bankMax().loanAmount())).isGreaterThan(new BigDecimal(res.recommended().loanAmount()));
        assertThat(new BigDecimal(res.conservative().loanAmount())).isLessThan(new BigDecimal(res.recommended().loanAmount()));
        assertThat(new BigDecimal(res.stressTestSafeLoanAmount())).isLessThan(new BigDecimal(res.recommended().loanAmount()));
        assertThat(res.targetLoanAssessment()).isNotNull();
        assertThat(res.targetLoanAssessment().status()).isEqualTo(LoanCalculatorService.AffordabilityStatus.COMFORTABLE);
    }

    @Test
    void protectsUserWithHighLivingExpensesWhereBankMaxCausesDeficit() {
        // Income $2,000, debts $0, expenses $1,500, buffer 15% ($300)
        // Net surplus = $500. Bank max = $800/mo -> -$300 deficit!
        // Finora safe = min(600, 500 - 300) = $200/mo -> leaves $300/mo buffer intact
        var res = service.assessAffordability(new LoanCalculatorService.LoanAffordabilityRequest(
                new BigDecimal("2000.00"),
                BigDecimal.ZERO,
                new BigDecimal("1500.00"),
                new BigDecimal("6.5"),
                60,
                LoanCalculatorService.InterestMethod.REDUCING_BALANCE,
                new BigDecimal("15.0"),
                BigDecimal.ZERO,
                new BigDecimal("30000.00"),
                2
        ));

        assertThat(res.limitingFactor()).isEqualTo(LoanCalculatorService.LimitingFactor.EXPENSES_AND_BUFFER);
        assertThat(res.bankMaxCausesDeficit()).isTrue();
        assertThat(new BigDecimal(res.bankMax().leftoverCashFlow())).isNegative();
        assertThat(new BigDecimal(res.recommended().monthlyPayment())).isLessThanOrEqualTo(new BigDecimal("200.00"));
        assertThat(new BigDecimal(res.recommended().leftoverCashFlow())).isGreaterThanOrEqualTo(new BigDecimal("300.00"));
        assertThat(res.targetLoanAssessment()).isNotNull();
        assertThat(res.targetLoanAssessment().status()).isEqualTo(LoanCalculatorService.AffordabilityStatus.RISKY);
    }

    @Test
    void recommendsZeroSafeBorrowingWhenExistingDebtsAlreadyExceedSafeDti() {
        // Income $2,000, existing debts $650 (32.5% DTI > 30% safe cap)
        var res = service.assessAffordability(new LoanCalculatorService.LoanAffordabilityRequest(
                new BigDecimal("2000.00"),
                new BigDecimal("650.00"),
                new BigDecimal("800.00"),
                new BigDecimal("8.0"),
                24,
                LoanCalculatorService.InterestMethod.FLAT_RATE,
                new BigDecimal("15.0"),
                BigDecimal.ZERO,
                new BigDecimal("3000.00"),
                2
        ));

        assertThat(res.limitingFactor()).isEqualTo(LoanCalculatorService.LimitingFactor.EXISTING_DEBT_LIMIT);
        assertThat(res.recommended().loanAmount()).isEqualTo("0.00");
        assertThat(res.recommended().monthlyPayment()).isEqualTo("0.00");
        assertThat(new BigDecimal(res.bankMax().loanAmount())).isPositive();
        assertThat(res.targetLoanAssessment().status()).isEqualTo(LoanCalculatorService.AffordabilityStatus.STRETCHED);
    }
}
