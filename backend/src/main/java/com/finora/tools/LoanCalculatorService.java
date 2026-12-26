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
    private static final BigDecimal TWELVE_HUNDRED = new BigDecimal("1200");
    private static final BigDecimal CONSERVATIVE_DTI_RATIO = new BigDecimal("0.20");
    private static final BigDecimal SAFE_DTI_RATIO = new BigDecimal("0.30");
    private static final BigDecimal BANK_MAX_DTI_RATIO = new BigDecimal("0.40");
    private static final BigDecimal DEFAULT_SAFETY_BUFFER_PCT = new BigDecimal("15.0");
    private static final BigDecimal STRESS_TEST_RATE_DELTA = new BigDecimal("2.0");

    public enum InterestMethod {
        REDUCING_BALANCE,
        FLAT_RATE
    }

    public enum LimitingFactor {
        SAFE_DTI_LIMIT,
        EXPENSES_AND_BUFFER,
        EXISTING_DEBT_LIMIT
    }

    public enum AffordabilityStatus {
        COMFORTABLE,
        STRETCHED,
        RISKY
    }

    public record LoanAffordabilityRequest(
            @NotNull @DecimalMin("0.01") BigDecimal monthlyIncome,
            @DecimalMin("0.00") BigDecimal existingMonthlyDebts,
            @DecimalMin("0.00") BigDecimal monthlyExpenses,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal annualInterestRate,
            @NotNull @Min(1) @Max(600) Integer termMonths,
            InterestMethod interestMethod,
            @DecimalMin("0.00") @DecimalMax("50.00") BigDecimal safetyBufferPercent,
            @DecimalMin("0.00") BigDecimal downPayment,
            @DecimalMin("0.00") BigDecimal desiredLoanAmount,
            Integer minorUnitDigits
    ) {}

    public record BorrowingTier(
            String monthlyPayment,
            String loanAmount,
            String totalPurchaseBudget,
            String totalInterest,
            String totalRepayment,
            String dtiPercent,
            String leftoverCashFlow
    ) {}

    public record TargetLoanAssessment(
            String desiredLoanAmount,
            String monthlyPayment,
            String dtiPercent,
            String leftoverCashFlow,
            String overSafeLimitAmount,
            AffordabilityStatus status
    ) {}

    public record LoanAffordabilityResponse(
            String monthlyIncome,
            String existingMonthlyDebts,
            String monthlyExpenses,
            String safetyBufferPercent,
            String safetyBufferAmount,
            String netDisposableBeforeLoan,
            String currentDtiPercent,
            String annualInterestRate,
            int termMonths,
            InterestMethod interestMethod,
            String downPayment,
            LimitingFactor limitingFactor,
            boolean bankMaxCausesDeficit,
            String stressTestApr,
            String stressTestSafeLoanAmount,
            BorrowingTier conservative,
            BorrowingTier recommended,
            BorrowingTier bankMax,
            TargetLoanAssessment targetLoanAssessment
    ) {}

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

    public LoanAffordabilityResponse assessAffordability(LoanAffordabilityRequest req) {
        int digits = req.minorUnitDigits() != null ? Math.min(Math.max(req.minorUnitDigits(), 0), 4) : 2;
        InterestMethod method = req.interestMethod() != null ? req.interestMethod() : InterestMethod.REDUCING_BALANCE;

        BigDecimal income = req.monthlyIncome();
        BigDecimal existingDebts = req.existingMonthlyDebts() != null ? req.existingMonthlyDebts() : BigDecimal.ZERO;
        BigDecimal expenses = req.monthlyExpenses() != null ? req.monthlyExpenses() : BigDecimal.ZERO;
        BigDecimal bufferPct = req.safetyBufferPercent() != null ? req.safetyBufferPercent() : DEFAULT_SAFETY_BUFFER_PCT;
        BigDecimal downPayment = req.downPayment() != null ? req.downPayment() : BigDecimal.ZERO;
        BigDecimal apr = req.annualInterestRate();
        int n = req.termMonths();

        BigDecimal netDisposableBeforeLoan = income.subtract(existingDebts).subtract(expenses);
        BigDecimal safetyBufferAmount = income.multiply(bufferPct, MC).divide(HUNDRED, digits, RoundingMode.HALF_UP);
        BigDecimal currentDtiPct = existingDebts.multiply(HUNDRED, MC).divide(income, 1, RoundingMode.HALF_UP);

        // Bank maximum: typically 40% total DTI (often ignores day-to-day living expenses)
        BigDecimal bankMaxMonthlyPayment = income.multiply(BANK_MAX_DTI_RATIO, MC)
                .subtract(existingDebts)
                .max(BigDecimal.ZERO)
                .setScale(digits, RoundingMode.DOWN);

        // Finora safe recommendation: respects BOTH 30% DTI and actual disposable cash flow after living expenses + buffer
        BigDecimal safeDtiCap = income.multiply(SAFE_DTI_RATIO, MC)
                .subtract(existingDebts)
                .max(BigDecimal.ZERO)
                .setScale(digits, RoundingMode.DOWN);
        BigDecimal safeCashFlowCap = netDisposableBeforeLoan.subtract(safetyBufferAmount)
                .max(BigDecimal.ZERO)
                .setScale(digits, RoundingMode.DOWN);
        BigDecimal recommendedMonthlyPayment = safeDtiCap.min(safeCashFlowCap);

        // Conservative / stress-free tier: 20% DTI and extra +10% buffer cushion
        BigDecimal conservativeDtiCap = income.multiply(CONSERVATIVE_DTI_RATIO, MC)
                .subtract(existingDebts)
                .max(BigDecimal.ZERO)
                .setScale(digits, RoundingMode.DOWN);
        BigDecimal conservativeBufferPct = bufferPct.add(BigDecimal.TEN).min(new BigDecimal("50.0"));
        BigDecimal conservativeBufferAmount = income.multiply(conservativeBufferPct, MC)
                .divide(HUNDRED, digits, RoundingMode.HALF_UP);
        BigDecimal conservativeCashFlowCap = netDisposableBeforeLoan.subtract(conservativeBufferAmount)
                .max(BigDecimal.ZERO)
                .setScale(digits, RoundingMode.DOWN);
        BigDecimal conservativeMonthlyPayment = recommendedMonthlyPayment
                .min(conservativeDtiCap.min(conservativeCashFlowCap));

        LimitingFactor limitingFactor;
        if (existingDebts.compareTo(income.multiply(SAFE_DTI_RATIO, MC)) >= 0) {
            limitingFactor = LimitingFactor.EXISTING_DEBT_LIMIT;
        } else if (safeCashFlowCap.compareTo(safeDtiCap) < 0) {
            limitingFactor = LimitingFactor.EXPENSES_AND_BUFFER;
        } else {
            limitingFactor = LimitingFactor.SAFE_DTI_LIMIT;
        }

        BorrowingTier conservativeTier = buildTier(conservativeMonthlyPayment, income, existingDebts, netDisposableBeforeLoan, downPayment, apr, n, method, digits);
        BorrowingTier recommendedTier = buildTier(recommendedMonthlyPayment, income, existingDebts, netDisposableBeforeLoan, downPayment, apr, n, method, digits);
        BorrowingTier bankMaxTier = buildTier(bankMaxMonthlyPayment, income, existingDebts, netDisposableBeforeLoan, downPayment, apr, n, method, digits);

        boolean bankMaxCausesDeficit = netDisposableBeforeLoan.subtract(bankMaxMonthlyPayment).signum() < 0;

        BigDecimal stressApr = apr.add(STRESS_TEST_RATE_DELTA).min(HUNDRED);
        BigDecimal stressSafeLoan = maxPrincipalFromMonthlyPayment(recommendedMonthlyPayment, stressApr, n, method, digits);

        TargetLoanAssessment targetAssessment = null;
        if (req.desiredLoanAmount() != null && req.desiredLoanAmount().signum() > 0) {
            BigDecimal desired = req.desiredLoanAmount();
            BigDecimal desiredPayment = monthlyPaymentForPrincipal(desired, apr, n, method, digits);
            BigDecimal desiredDti = existingDebts.add(desiredPayment)
                    .multiply(HUNDRED, MC)
                    .divide(income, 1, RoundingMode.HALF_UP);
            BigDecimal desiredLeftover = netDisposableBeforeLoan.subtract(desiredPayment);
            BigDecimal safePrincipal = maxPrincipalFromMonthlyPayment(recommendedMonthlyPayment, apr, n, method, digits);
            BigDecimal overSafe = desired.subtract(safePrincipal).max(BigDecimal.ZERO);

            AffordabilityStatus status;
            if (desiredPayment.compareTo(recommendedMonthlyPayment) <= 0 && desiredLeftover.signum() >= 0) {
                status = AffordabilityStatus.COMFORTABLE;
            } else if (desiredPayment.compareTo(bankMaxMonthlyPayment) <= 0 && desiredLeftover.signum() >= 0) {
                status = AffordabilityStatus.STRETCHED;
            } else {
                status = AffordabilityStatus.RISKY;
            }

            targetAssessment = new TargetLoanAssessment(
                    MoneyMath.formatAmount(desired, digits),
                    MoneyMath.formatAmount(desiredPayment, digits),
                    desiredDti.toPlainString(),
                    MoneyMath.formatAmount(desiredLeftover, digits),
                    MoneyMath.formatAmount(overSafe, digits),
                    status
            );
        }

        return new LoanAffordabilityResponse(
                MoneyMath.formatAmount(income, digits),
                MoneyMath.formatAmount(existingDebts, digits),
                MoneyMath.formatAmount(expenses, digits),
                bufferPct.stripTrailingZeros().toPlainString(),
                MoneyMath.formatAmount(safetyBufferAmount, digits),
                MoneyMath.formatAmount(netDisposableBeforeLoan, digits),
                currentDtiPct.toPlainString(),
                apr.stripTrailingZeros().toPlainString(),
                n,
                method,
                MoneyMath.formatAmount(downPayment, digits),
                limitingFactor,
                bankMaxCausesDeficit,
                stressApr.stripTrailingZeros().toPlainString(),
                MoneyMath.formatAmount(stressSafeLoan, digits),
                conservativeTier,
                recommendedTier,
                bankMaxTier,
                targetAssessment
        );
    }

    private BorrowingTier buildTier(
            BigDecimal monthlyPayment,
            BigDecimal income,
            BigDecimal existingDebts,
            BigDecimal netDisposableBeforeLoan,
            BigDecimal downPayment,
            BigDecimal apr,
            int n,
            InterestMethod method,
            int digits
    ) {
        BigDecimal loanAmount = maxPrincipalFromMonthlyPayment(monthlyPayment, apr, n, method, digits);
        BigDecimal actualMonthlyPayment = loanAmount.signum() > 0
                ? monthlyPaymentForPrincipal(loanAmount, apr, n, method, digits)
                : BigDecimal.ZERO;
        BigDecimal totalRepayment = actualMonthlyPayment.multiply(BigDecimal.valueOf(n)).setScale(digits, RoundingMode.HALF_UP);
        BigDecimal totalInterest = totalRepayment.subtract(loanAmount).max(BigDecimal.ZERO);
        BigDecimal totalPurchaseBudget = loanAmount.add(downPayment);
        BigDecimal dtiPct = existingDebts.add(actualMonthlyPayment)
                .multiply(HUNDRED, MC)
                .divide(income, 1, RoundingMode.HALF_UP);
        BigDecimal leftover = netDisposableBeforeLoan.subtract(actualMonthlyPayment);

        return new BorrowingTier(
                MoneyMath.formatAmount(actualMonthlyPayment, digits),
                MoneyMath.formatAmount(loanAmount, digits),
                MoneyMath.formatAmount(totalPurchaseBudget, digits),
                MoneyMath.formatAmount(totalInterest, digits),
                MoneyMath.formatAmount(totalRepayment, digits),
                dtiPct.toPlainString(),
                MoneyMath.formatAmount(leftover, digits)
        );
    }

    BigDecimal maxPrincipalFromMonthlyPayment(
            BigDecimal monthlyPayment,
            BigDecimal apr,
            int n,
            InterestMethod method,
            int digits
    ) {
        if (monthlyPayment == null || monthlyPayment.signum() <= 0 || n <= 0) {
            return BigDecimal.ZERO.setScale(digits, RoundingMode.DOWN);
        }
        if (method == InterestMethod.FLAT_RATE) {
            BigDecimal invN = BigDecimal.ONE.divide(BigDecimal.valueOf(n), MC);
            BigDecimal ratePerMonth = apr.divide(TWELVE_HUNDRED, MC);
            BigDecimal factor = invN.add(ratePerMonth, MC);
            return monthlyPayment.divide(factor, digits, RoundingMode.DOWN);
        }
        BigDecimal monthlyRate = apr.divide(HUNDRED, MC).divide(TWELVE, MC);
        if (monthlyRate.signum() == 0) {
            return monthlyPayment.multiply(BigDecimal.valueOf(n)).setScale(digits, RoundingMode.DOWN);
        }
        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate, MC);
        BigDecimal factor = onePlusR.pow(n, MC);
        BigDecimal numerator = factor.subtract(BigDecimal.ONE, MC);
        BigDecimal denominator = monthlyRate.multiply(factor, MC);
        return monthlyPayment.multiply(numerator, MC).divide(denominator, digits, RoundingMode.DOWN);
    }

    private BigDecimal monthlyPaymentForPrincipal(
            BigDecimal principal,
            BigDecimal apr,
            int n,
            InterestMethod method,
            int digits
    ) {
        if (principal == null || principal.signum() <= 0 || n <= 0) {
            return BigDecimal.ZERO.setScale(digits, RoundingMode.HALF_UP);
        }
        if (method == InterestMethod.FLAT_RATE) {
            BigDecimal years = BigDecimal.valueOf(n).divide(TWELVE, MC);
            BigDecimal flatTotalInterest = principal.multiply(apr, MC).divide(HUNDRED, MC).multiply(years, MC);
            BigDecimal monthlyInterest = flatTotalInterest.divide(BigDecimal.valueOf(n), digits, RoundingMode.HALF_UP);
            BigDecimal baseMonthlyPrincipal = principal.divide(BigDecimal.valueOf(n), digits, RoundingMode.HALF_UP);
            return baseMonthlyPrincipal.add(monthlyInterest);
        }
        BigDecimal monthlyRate = apr.divide(HUNDRED, MC).divide(TWELVE, MC);
        if (monthlyRate.signum() == 0) {
            return principal.divide(BigDecimal.valueOf(n), digits, RoundingMode.HALF_UP);
        }
        BigDecimal onePlusR = BigDecimal.ONE.add(monthlyRate, MC);
        BigDecimal factor = onePlusR.pow(n, MC);
        return principal.multiply(monthlyRate, MC).multiply(factor, MC)
                .divide(factor.subtract(BigDecimal.ONE, MC), digits, RoundingMode.HALF_UP);
    }
}
