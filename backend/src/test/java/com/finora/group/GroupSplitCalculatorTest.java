package com.finora.group;

import com.finora.common.error.FinoraException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GroupSplitCalculatorTest {

    @Test
    void equalSplitDistributesRemainderDeterministicallyAndSumsToExactTotal() {
        UUID a = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID b = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID c = UUID.fromString("00000000-0000-0000-0000-000000000003");

        var splits = GroupSplitCalculator.computeSplits(
                GroupEnums.SplitType.EQUAL,
                new BigDecimal("100.00"),
                2,
                List.of(
                        new GroupSplitCalculator.SplitInput(c, null, null),
                        new GroupSplitCalculator.SplitInput(a, null, null),
                        new GroupSplitCalculator.SplitInput(b, null, null)
                )
        );

        assertThat(splits).hasSize(3);
        assertThat(splits.get(0).memberId()).isEqualTo(a);
        assertThat(splits.get(0).shareAmount()).isEqualByComparingTo("33.34");
        assertThat(splits.get(1).shareAmount()).isEqualByComparingTo("33.33");
        assertThat(splits.get(2).shareAmount()).isEqualByComparingTo("33.33");

        BigDecimal sum = splits.stream().map(GroupSplitCalculator.ComputedSplit::shareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo("100.00");
    }

    @Test
    void percentageSplitValidates100PercentAndAssignsRoundingRemainder() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();

        var splits = GroupSplitCalculator.computeSplits(
                GroupEnums.SplitType.PERCENTAGE,
                new BigDecimal("100.00"),
                2,
                List.of(
                        new GroupSplitCalculator.SplitInput(a, null, new BigDecimal("33.33")),
                        new GroupSplitCalculator.SplitInput(b, null, new BigDecimal("33.33")),
                        new GroupSplitCalculator.SplitInput(c, null, new BigDecimal("33.34"))
                )
        );

        BigDecimal sum = splits.stream().map(GroupSplitCalculator.ComputedSplit::shareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo("100.00");
    }

    @Test
    void customSplitRejectsMismatchTotal() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();

        assertThatThrownBy(() -> GroupSplitCalculator.computeSplits(
                GroupEnums.SplitType.CUSTOM,
                new BigDecimal("100.00"),
                2,
                List.of(
                        new GroupSplitCalculator.SplitInput(a, new BigDecimal("60.00"), null),
                        new GroupSplitCalculator.SplitInput(b, new BigDecimal("30.00"), null)
                )
        ))
                .isInstanceOf(FinoraException.class)
                .extracting(e -> ((FinoraException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void greedySettlementAlgorithmMinimizesPaymentsAndSettlesToZero() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();

        // §6.2 example: A=+80, B=-10, C=-70 -> C pays A 70, B pays A 10
        var suggestions = GroupSplitCalculator.suggestSettlements(List.of(
                new GroupSplitCalculator.MemberBalanceInput(a, new BigDecimal("80.00")),
                new GroupSplitCalculator.MemberBalanceInput(b, new BigDecimal("-10.00")),
                new GroupSplitCalculator.MemberBalanceInput(c, new BigDecimal("-70.00"))
        ), 2);

        assertThat(suggestions).hasSize(2);
        assertThat(suggestions.get(0).fromMemberId()).isEqualTo(c);
        assertThat(suggestions.get(0).toMemberId()).isEqualTo(a);
        assertThat(suggestions.get(0).amount()).isEqualByComparingTo("70.00");
        assertThat(suggestions.get(1).fromMemberId()).isEqualTo(b);
        assertThat(suggestions.get(1).toMemberId()).isEqualTo(a);
        assertThat(suggestions.get(1).amount()).isEqualByComparingTo("10.00");
    }
}
