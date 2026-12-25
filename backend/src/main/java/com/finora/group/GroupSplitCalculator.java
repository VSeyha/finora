package com.finora.group;

import com.finora.common.currency.MoneyMath;
import com.finora.common.error.FinoraException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Pure, deterministic BigDecimal financial engine for Group Expense Sharing:
 * - Equal split with currency-unit remainder distribution (FR-GRP-05 / BR-GRP-11)
 * - Custom amount split with exact-sum validation (FR-GRP-06 / BR-GRP-10)
 * - Percentage split with 100% validation + largest-remainder rounding (FR-GRP-07 / BR-GRP-12)
 * - Greedy debt-settlement algorithm minimizing payment count (FR-GRP-11 / §6.3)
 */
public final class GroupSplitCalculator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private GroupSplitCalculator() {}

    public record SplitInput(UUID memberId, BigDecimal amount, BigDecimal percentage) {}

    public record ComputedSplit(UUID memberId, BigDecimal shareAmount, BigDecimal percentage) {}

    public record MemberBalanceInput(UUID memberId, BigDecimal netBalance) {}

    public record SuggestedTransfer(UUID fromMemberId, UUID toMemberId, BigDecimal amount) {}

    public static List<ComputedSplit> computeSplits(
            GroupEnums.SplitType splitType,
            BigDecimal rawTotalAmount,
            int minorUnitDigits,
            List<SplitInput> rawInputs
    ) {
        if (rawTotalAmount == null || rawTotalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw FinoraException.badRequest("invalid-expense-amount", "Expense amount must be greater than zero.");
        }
        if (rawInputs == null || rawInputs.isEmpty()) {
            throw FinoraException.badRequest("missing-participants", "An expense must include at least one participant.");
        }

        // Deduplicate & preserve deterministic order by member ID
        Set<UUID> seen = new HashSet<>();
        for (SplitInput input : rawInputs) {
            if (input.memberId() == null) {
                throw FinoraException.badRequest("invalid-participant", "Participant member ID is required.");
            }
            if (!seen.add(input.memberId())) {
                throw FinoraException.badRequest("duplicate-participant", "Each participant may appear only once per expense.");
            }
        }

        BigDecimal total = MoneyMath.scaleForCurrency(rawTotalAmount, minorUnitDigits);
        BigDecimal unit = BigDecimal.ONE.movePointLeft(minorUnitDigits);

        return switch (splitType) {
            case EQUAL -> computeEqual(total, minorUnitDigits, unit, rawInputs);
            case CUSTOM -> computeCustom(total, minorUnitDigits, rawInputs);
            case PERCENTAGE -> computePercentage(total, minorUnitDigits, unit, rawInputs);
        };
    }

    private static List<ComputedSplit> computeEqual(
            BigDecimal total,
            int digits,
            BigDecimal unit,
            List<SplitInput> inputs
    ) {
        List<UUID> sortedIds = inputs.stream()
                .map(SplitInput::memberId)
                .sorted(Comparator.comparing(UUID::toString))
                .toList();

        int n = sortedIds.size();
        BigDecimal base = total.divide(BigDecimal.valueOf(n), digits, RoundingMode.DOWN);
        BigDecimal remainder = total.subtract(base.multiply(BigDecimal.valueOf(n)));
        int extraUnits = remainder.divide(unit, 0, RoundingMode.HALF_UP).intValueExact();

        List<ComputedSplit> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            BigDecimal share = i < extraUnits ? base.add(unit) : base;
            result.add(new ComputedSplit(sortedIds.get(i), MoneyMath.scaleForStorage(share), null));
        }
        return result;
    }

    private static List<ComputedSplit> computeCustom(
            BigDecimal total,
            int digits,
            List<SplitInput> inputs
    ) {
        BigDecimal sum = BigDecimal.ZERO;
        boolean anyPositive = false;
        List<ComputedSplit> result = new ArrayList<>(inputs.size());

        for (SplitInput input : inputs) {
            if (input.amount() == null || input.amount().compareTo(BigDecimal.ZERO) < 0) {
                throw FinoraException.badRequest("invalid-split-amount", "All custom split amounts must be >= 0.");
            }
            BigDecimal scaled = MoneyMath.scaleForCurrency(input.amount(), digits);
            if (scaled.compareTo(BigDecimal.ZERO) > 0) {
                anyPositive = true;
            }
            sum = sum.add(scaled);
            result.add(new ComputedSplit(input.memberId(), MoneyMath.scaleForStorage(scaled), null));
        }

        if (!anyPositive) {
            throw FinoraException.badRequest("invalid-split-amount", "At least one participant share must be greater than zero.");
        }
        if (sum.compareTo(total) != 0) {
            throw FinoraException.badRequest(
                    "split-sum-mismatch",
                    "Custom split total (" + sum.toPlainString() + ") must equal expense amount (" + total.toPlainString() + ")."
            );
        }
        return result;
    }

    private static List<ComputedSplit> computePercentage(
            BigDecimal total,
            int digits,
            BigDecimal unit,
            List<SplitInput> inputs
    ) {
        BigDecimal pctSum = BigDecimal.ZERO;
        for (SplitInput input : inputs) {
            if (input.percentage() == null || input.percentage().compareTo(BigDecimal.ZERO) < 0) {
                throw FinoraException.badRequest("invalid-split-percentage", "All percentages must be >= 0.");
            }
            pctSum = pctSum.add(input.percentage());
        }
        if (pctSum.compareTo(ONE_HUNDRED) != 0) {
            throw FinoraException.badRequest(
                    "percentage-sum-mismatch",
                    "Split percentages must total exactly 100% (got " + pctSum.stripTrailingZeros().toPlainString() + "%)."
            );
        }

        record RemainderRow(UUID memberId, BigDecimal pct, BigDecimal floored, BigDecimal fraction) {}

        List<RemainderRow> rows = new ArrayList<>(inputs.size());
        BigDecimal allocated = BigDecimal.ZERO;
        for (SplitInput input : inputs) {
            BigDecimal exact = total.multiply(input.percentage()).divide(ONE_HUNDRED, digits + 6, RoundingMode.HALF_UP);
            BigDecimal floored = exact.setScale(digits, RoundingMode.DOWN);
            BigDecimal fraction = exact.subtract(floored);
            allocated = allocated.add(floored);
            rows.add(new RemainderRow(input.memberId(), input.percentage(), floored, fraction));
        }

        BigDecimal remainder = total.subtract(allocated);
        int extraUnits = remainder.divide(unit, 0, RoundingMode.HALF_UP).intValueExact();

        // Largest-remainder method (Hamilton) with deterministic UUID tie-breaker
        List<RemainderRow> ranked = new ArrayList<>(rows);
        ranked.sort(Comparator.comparing(RemainderRow::fraction).reversed()
                .thenComparing(r -> r.memberId().toString()));

        Set<UUID> bonusIds = new HashSet<>();
        for (int i = 0; i < extraUnits && i < ranked.size(); i++) {
            bonusIds.add(ranked.get(i).memberId());
        }

        List<ComputedSplit> result = new ArrayList<>(rows.size());
        for (RemainderRow row : rows) {
            BigDecimal share = bonusIds.contains(row.memberId()) ? row.floored().add(unit) : row.floored();
            result.add(new ComputedSplit(
                    row.memberId(),
                    MoneyMath.scaleForStorage(share),
                    row.pct().setScale(4, RoundingMode.HALF_UP)
            ));
        }
        return result;
    }

    /**
     * Greedy debt-settlement algorithm (§6.3):
     * Separates creditors (> 0) and debtors (< 0), sorts by largest absolute balance,
     * and matches largest debtor with largest creditor until settled.
     */
    public static List<SuggestedTransfer> suggestSettlements(List<MemberBalanceInput> balances, int minorUnitDigits) {
        class Bucket {
            final UUID memberId;
            BigDecimal amount;
            Bucket(UUID memberId, BigDecimal amount) {
                this.memberId = memberId;
                this.amount = amount;
            }
        }

        List<Bucket> creditors = new ArrayList<>();
        List<Bucket> debtors = new ArrayList<>();
        for (MemberBalanceInput b : balances) {
            BigDecimal scaled = MoneyMath.scaleForCurrency(b.netBalance(), minorUnitDigits);
            int cmp = scaled.compareTo(BigDecimal.ZERO);
            if (cmp > 0) {
                creditors.add(new Bucket(b.memberId(), scaled));
            } else if (cmp < 0) {
                debtors.add(new Bucket(b.memberId(), scaled.abs()));
            }
        }

        Comparator<Bucket> byLargestDesc = Comparator.comparing((Bucket b) -> b.amount).reversed()
                .thenComparing(b -> b.memberId.toString());

        List<SuggestedTransfer> suggestions = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            creditors.sort(byLargestDesc);
            debtors.sort(byLargestDesc);

            Bucket creditor = creditors.get(0);
            Bucket debtor = debtors.get(0);
            BigDecimal transfer = creditor.amount.min(debtor.amount);
            if (transfer.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            suggestions.add(new SuggestedTransfer(debtor.memberId, creditor.memberId, MoneyMath.scaleForStorage(transfer)));
            creditor.amount = creditor.amount.subtract(transfer);
            debtor.amount = debtor.amount.subtract(transfer);

            if (creditor.amount.compareTo(BigDecimal.ZERO) == 0) {
                creditors.remove(0);
            }
            if (debtor.amount.compareTo(BigDecimal.ZERO) == 0) {
                debtors.remove(0);
            }
        }
        return suggestions;
    }
}
