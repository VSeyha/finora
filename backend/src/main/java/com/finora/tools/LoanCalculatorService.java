package com.finora.tools;

import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
public class LoanCalculatorService {

    private static final MathContext MC = new MathContext(16, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWELVE = new BigDecimal("12");

    public enum InterestMethod {
        REDUCING_BALANCE,
        FLAT_RATE
    }

    public record LoanCalculationRequest(
            @NotNull @DecimalMin("0.01") BigDecimal assetPrice,
            @DecimalMin("0.00") BigDecimal downPayment,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal annualInterestRate,
            @NotNull @Min(1) @Max(600) Integer termMonths,
            InterestMethod interestMethod,
            @DecimalMin("0.00") BigDecimal extraMonthlyPayment,
            Integer minorUnitDigits
    ) {}

    public record AmortizationRow(
            int month,
            String payment,
            String principal,
            String interest,
            String extraPayment,
            String remainingBalance
    ) {}

    public record LoanCalculationResponse(
            String assetPrice,
            String downPayment,
            String downPaymentPercent,
            String loanPrincipal,
            String annualInterestRate,
            int termMonths,
            int actualMonths,
            InterestMethod interestMethod,
            String monthlyPayment,
            String totalInterest,
            String totalRepayment,
            String totalCost,
            List<AmortizationRow> schedule
    ) {}

    public LoanCalculationResponse calculate(LoanCalculationRequest req) {
        int digits = req.minorUnitDigits() != null ? Math.min(Math.max(req.minorUnitDigits(), 0), 4) : 2;
        InterestMethod method = req.interestMethod() != null ? req.interestMethod() : InterestMethod.REDUCING_BALANCE;

        BigDecimal assetPrice = req.assetPrice();
        BigDecimal downPayment = req.downPayment() != null ? req.downPayment() : BigDecimal.ZERO;
        if (downPayment.compareTo(assetPrice) > 0) {
            throw FinoraException.badRequest("invalid-down-payment", "Down payment cannot exceed asset price.");
        }

        BigDecimal principal = assetPrice.subtract(downPayment);
        BigDecimal extra = req.extraMonthlyPayment() != null ? req.extraMonthlyPayment() : BigDecimal.ZERO;
        BigDecimal apr = req.annualInterestRate();
        int n = req.termMonths();

        BigDecimal downPct = assetPrice.signum() > 0
                ? downPayment.multiply(HUNDRED).divide(assetPrice, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        if (principal.signum() == 0) {
            return new LoanCalculationResponse(
                    MoneyMath.formatAmount(assetPrice, digits),
                    MoneyMath.formatAmount(downPayment, digits),
                    downPct.toPlainString(),
                    MoneyMath.formatAmount(BigDecimal.ZERO, digits),
                    apr.stripTrailingZeros().toPlainString(),
                    n, 0, method,
                    MoneyMath.formatAmount(BigDecimal.ZERO, digits),
                    MoneyMath.formatAmount(BigDecimal.ZERO, digits),
                    MoneyMath.formatAmount(BigDecimal.ZERO, digits),
                    MoneyMath.formatAmount(downPayment, digits),
                    List.of()
            );
        }

        List<AmortizationRow> schedule = new ArrayList<>(n);
        BigDecimal monthlyPayment;
        BigDecimal totalInterest = BigDecimal.ZERO;
        BigDecimal totalRepayment = BigDecimal.ZERO;
        BigDecimal balance = principal;

        if (method == InterestMethod.FLAT_RATE) {
            BigDecimal years = BigDecimal.valueOf(n).divide(TWELVE, MC);
            BigDecimal flatTotalInterest = principal.multiply(apr).divide(HUNDRED, MC).multiply(years, MC);
            BigDecimal monthlyInterest = flatTotalInterest.divide(BigDecimal.valueOf(n), digits, RoundingMode.HALF_UP);
            BigDecimal baseMonthlyPrincipal = principal.divide(BigDecimal.valueOf(n), digits, RoundingMode.HALF_UP);
            monthlyPayment = baseMonthlyPrincipal.add(monthlyInterest);

            for (int m = 1; m <= n && balance.signum() > 0; m++) {
                BigDecimal interestPart = monthlyInterest;
                BigDecimal principalPart = (m == n || baseMonthlyPrincipal.compareTo(balance) >= 0)
                        ? balance
                        : baseMonthlyPrincipal;
                BigDecimal extraPart = extra.min(balance.subtract(principalPart).max(BigDecimal.ZERO));
                BigDecimal totalPrincipalPaid = principalPart.add(extraPart);
                balance = balance.subtract(totalPrincipalPaid).max(BigDecimal.ZERO);
                BigDecimal paymentThisMonth = totalPrincipalPaid.add(interestPart);

                totalInterest = totalInterest.add(interestPart);
                totalRepayment = totalRepayment.add(paymentThisMonth);

                schedule.add(new AmortizationRow(
                        m,
                        MoneyMath.formatAmount(paymentThisMonth, digits),
                        MoneyMath.formatAmount(principalPart, digits),
                        MoneyMath.formatAmount(interestPart, digits),
                        MoneyMath.formatAmount(extraPart, digits),
                        MoneyMath.formatAmount(balance, digits)
                ));
            }
        } else {
            BigDecimal monthlyRate = apr.divide(HUNDRED, MC).divide(TWELVE, MC);
            if (monthlyRate.signum() == 0) {
                monthlyPayment = principal.divide(BigDecimal.valueOf(n), digits, RoundingMode.HALF_UP);
            } else {
                // M = P * r * (1+r)^n / ((1+r)^n - 1)
                BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate, MC);
                BigDecimal factor = onePlusR.pow(n, MC);
                monthlyPayment = principal.multiply(monthlyRate, MC).multiply(factor, MC)
                        .divide(factor.subtract(BigDecimal.ONE, MC), digits, RoundingMode.HALF_UP);
            }

            for (int m = 1; m <= n && balance.signum() > 0; m++) {
                BigDecimal interestPart = balance.multiply(monthlyRate, MC).setScale(digits, RoundingMode.HALF_UP);
                BigDecimal scheduledPrincipal = monthlyPayment.subtract(interestPart);
                if (scheduledPrincipal.signum() < 0) scheduledPrincipal = BigDecimal.ZERO;

                BigDecimal principalPart;
                BigDecimal extraPart;
                if (m == n || scheduledPrincipal.compareTo(balance) >= 0) {
                    principalPart = balance;
                    extraPart = BigDecimal.ZERO;
                } else {
                    principalPart = scheduledPrincipal;
                    BigDecimal remainingAfterScheduled = balance.subtract(principalPart);
                    extraPart = extra.min(remainingAfterScheduled.max(BigDecimal.ZERO));
                }

                BigDecimal totalPrincipalPaid = principalPart.add(extraPart);
                balance = balance.subtract(totalPrincipalPaid).max(BigDecimal.ZERO);
                BigDecimal paymentThisMonth = totalPrincipalPaid.add(interestPart);

                totalInterest = totalInterest.add(interestPart);
                totalRepayment = totalRepayment.add(paymentThisMonth);

                schedule.add(new AmortizationRow(
                        m,
                        MoneyMath.formatAmount(paymentThisMonth, digits),
                        MoneyMath.formatAmount(principalPart, digits),
                        MoneyMath.formatAmount(interestPart, digits),
                        MoneyMath.formatAmount(extraPart, digits),
                        MoneyMath.formatAmount(balance, digits)
                ));
            }
        }

        BigDecimal totalCost = downPayment.add(totalRepayment);

        return new LoanCalculationResponse(
                MoneyMath.formatAmount(assetPrice, digits),
                MoneyMath.formatAmount(downPayment, digits),
                downPct.toPlainString(),
                MoneyMath.formatAmount(principal, digits),
                apr.stripTrailingZeros().toPlainString(),
                n,
                schedule.size(),
                method,
                MoneyMath.formatAmount(monthlyPayment, digits),
                MoneyMath.formatAmount(totalInterest, digits),
                MoneyMath.formatAmount(totalRepayment, digits),
                MoneyMath.formatAmount(totalCost, digits),
                schedule
        );
    }
}
