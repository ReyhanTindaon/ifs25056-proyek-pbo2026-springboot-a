package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.usecase.EquityCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EquityCalculatorTests {
    private final EquityCalculator calculator = new EquityCalculator();

    @Test
    void largestRemainderAllocatesExactlyOneHundredPercentWithStableTies() {
        List<EquityCalculator.Allocation> result = calculator.calculate(List.of(
                item(1, "1"), item(2, "1"), item(3, "1")), decimal("50"), decimal("900"));

        assertEquals(List.of(decimal("33.34"), decimal("33.33"), decimal("33.33")),
                result.stream().map(EquityCalculator.Allocation::sharePercent).toList());
        assertEquals(decimal("100.00"), result.stream().map(EquityCalculator.Allocation::sharePercent)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(decimal("150.03"), result.get(0).royalty());
        assertEquals(decimal("149.99"), result.get(1).royalty());
    }

    @Test
    void calculatesUnequalSharesAndRoundsRoyaltyHalfUp() {
        List<EquityCalculator.Allocation> result = calculator.calculate(List.of(
                item(1, "1"), item(2, "2")), decimal("50"), decimal("1.01"));
        assertEquals(decimal("33.33"), result.get(0).sharePercent());
        assertEquals(decimal("66.67"), result.get(1).sharePercent());
        assertEquals(decimal("0.17"), result.get(0).royalty());
        assertEquals(decimal("0.34"), result.get(1).royalty());
    }

    @Test
    void zeroTotalReturnsZeroSharesAndRoyalties() {
        List<EquityCalculator.Allocation> result = calculator.calculate(List.of(
                item(1, "0"), item(2, "0")), decimal("100"), decimal("1000"));
        assertEquals(List.of(decimal("0.00"), decimal("0.00")),
                result.stream().map(EquityCalculator.Allocation::sharePercent).toList());
        assertEquals(List.of(decimal("0.00"), decimal("0.00")),
                result.stream().map(EquityCalculator.Allocation::royalty).toList());
        assertEquals(List.of(), calculator.calculate(List.of(), decimal("25"), decimal("100")));
    }

    @Test
    void roundsWeightedMoneyToTwoPlacesHalfUpBeforeAllocation() {
        List<EquityCalculator.Allocation> result = calculator.calculate(List.of(
                item(1, "1.005"), item(2, "1.005")), decimal("0"), decimal("99"));
        assertEquals(decimal("50.00"), result.get(0).sharePercent());
        assertEquals(decimal("0.00"), result.get(0).royalty());
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(null, decimal("1"), decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(List.of(), null, decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(List.of(), decimal("1"), null));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(List.of(), decimal("-1"), decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(List.of(), decimal("100.01"), decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(List.of(), decimal("1"), decimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                java.util.Arrays.asList((EquityCalculator.WeightedMember) null), decimal("1"), decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                List.of(new EquityCalculator.WeightedMember(1, null)), decimal("1"), decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                List.of(item(0, "1")), decimal("1"), decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                List.of(item(1, "-1")), decimal("1"), decimal("1")));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                List.of(item(1, "1"), item(1, "2")), decimal("1"), decimal("1")));
    }

    @Test
    void calculatesVerifiedHoursCapitalAndIpWithHourlyRateOverride() {
        VaultMember member = new VaultMember(1, 1, "Member", null, 1);
        MemberRole role = new MemberRole(1, 1, "Role", decimal("10"));
        List<Contribution> contributions = List.of(
                contribution(ContributionType.HOURS, decimal("2"), null, ContributionStatus.VERIFIED),
                contribution(ContributionType.CAPITAL, null, decimal("30"), ContributionStatus.VERIFIED),
                contribution(ContributionType.IP, null, decimal("10"), ContributionStatus.VERIFIED),
                contribution(ContributionType.HOURS, decimal("100"), null, ContributionStatus.PENDING));

        List<EquityCalculator.Allocation> result = calculator.calculate(List.of(member), List.of(role), contributions,
                new RiskWeights(), decimal("50"), decimal("1000"), Map.of(1, decimal("100")));

        assertEquals(decimal("100.00"), result.getFirst().sharePercent());
        assertEquals(decimal("500.00"), result.getFirst().royalty());
    }

    @Test
    void rejectsInvalidContributionCalculationInputs() {
        VaultMember member = new VaultMember(1, 1, "Member", null, 1);
        MemberRole role = new MemberRole(1, 1, "Role", decimal("10"));
        List<VaultMember> members = List.of(member);
        List<MemberRole> roles = List.of(role);
        RiskWeights weights = new RiskWeights();

        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                null, roles, List.of(), weights, decimal("1"), decimal("1"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, null, List.of(), weights, decimal("1"), decimal("1"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, roles, null, weights, decimal("1"), decimal("1"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, roles, List.of(), null, decimal("1"), decimal("1"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, roles, List.of(), weights, decimal("1"), decimal("1"), null));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                Arrays.asList((VaultMember) null), roles, List.of(), weights, decimal("1"), decimal("1"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, Collections.singletonList(null), List.of(), weights, decimal("1"), decimal("1"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, List.of(new MemberRole(2, 1, "Other", decimal("1"))), List.of(), weights,
                decimal("1"), decimal("1"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, roles, List.of(), weights, decimal("1"), decimal("1"), Collections.singletonMap(1, null)));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, roles, List.of(), weights, decimal("1"), decimal("1"), Map.of(1, decimal("-1"))));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
                members, roles, Arrays.asList((Contribution) null), weights, decimal("1"), decimal("1"), Map.of()));
    }

    @Test
    void leftMemberIsExcludedFromNewEquityShares() {
        VaultMember active = new VaultMember(1, 1, "Active", null, 1);
        VaultMember left = new VaultMember(2, 1, "Left", null, 1, VaultMemberStatus.LEFT);
        MemberRole role = new MemberRole(1, 1, "Role", decimal("10"));
        List<Contribution> contributions = List.of(
                new Contribution(1, 1, 1, ContributionType.CAPITAL, LocalDate.now(), null, decimal("100"),
                        null, null, ContributionStatus.VERIFIED, LocalDateTime.now()),
                new Contribution(2, 1, 2, ContributionType.CAPITAL, LocalDate.now(), null, decimal("900"),
                        null, null, ContributionStatus.VERIFIED, LocalDateTime.now()));

        List<EquityCalculator.Allocation> allocations = calculator.calculate(List.of(active, left), List.of(role),
                contributions, new RiskWeights(), decimal("0"), decimal("0"));

        assertEquals(decimal("100.00"), allocations.getFirst().sharePercent());
        assertEquals(decimal("0.00"), allocations.getLast().sharePercent());
    }

    private static Contribution contribution(ContributionType type, BigDecimal hours, BigDecimal amount,
                                             ContributionStatus status) {
        return new Contribution(1, 1, 1, type, LocalDate.of(2026, 12, 1), hours, amount, null, null, status,
                LocalDateTime.of(2026, 12, 1, 10, 0));
    }

    private static EquityCalculator.WeightedMember item(int id, String value) {
        return new EquityCalculator.WeightedMember(id, decimal(value));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
