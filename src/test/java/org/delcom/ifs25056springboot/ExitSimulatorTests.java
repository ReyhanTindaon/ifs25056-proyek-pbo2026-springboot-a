package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.usecase.EquityCalculator;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExitSimulatorTests {
    private static final LocalDate EXIT_DATE = LocalDate.of(2026, 1, 1);
    private final ExitSimulator simulator = new ExitSimulator(new EquityCalculator());
    private final Vault vault = vault(new RiskWeights());
    private final VaultMember leaver = member(1, 1, VaultMemberStatus.ACTIVE);
    private final List<VaultMember> members = List.of(leaver,
            member(2, 2, VaultMemberStatus.ACTIVE), member(3, 3, VaultMemberStatus.ACTIVE));
    private final List<MemberRole> roles = List.of(
            role(1, "10"), role(2, "10"), role(3, "10"));
    private final List<Contribution> contributions = List.of(
            item(1, 1, ContributionType.HOURS, "2", null, "2024-01-01", ContributionStatus.VERIFIED),
            item(2, 1, ContributionType.CAPITAL, null, "100", "2024-01-01", ContributionStatus.VERIFIED),
            item(3, 1, ContributionType.IP, null, "50", "2024-01-01", ContributionStatus.VERIFIED),
            item(4, 2, ContributionType.CAPITAL, null, "200", "2024-01-01", ContributionStatus.VERIFIED),
            item(5, 3, ContributionType.CAPITAL, null, "300", "2024-01-01", ContributionStatus.VERIFIED));

    @Test
    void calculatesGoodLeaverVestingAndFullWeightedExitValue() {
        ExitSimulator.SimulationResult full = simulate(ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE,
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("0")),
                contributions);
        ExitSimulator.SimulationResult beforeCliff = simulate(ExitSimulator.LeaverType.GOOD_LEAVER,
                LocalDate.of(2024, 3, 1),
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("0")), contributions);

        assertEquals(24, full.monthsWorked());
        assertEquals(decimal("1.0000000000"), full.vestedRatio());
        assertEquals(decimal("270.00"), full.weightedValue());
        assertEquals(decimal("270.00"), full.exitValue());
        assertEquals(2, beforeCliff.monthsWorked());
        assertEquals(decimal("0.0833333333"), beforeCliff.vestedRatio());
        assertEquals(decimal("22.50"), beforeCliff.exitValue());
    }

    @Test
    void calculatesBadLeaverCapitalOnlyAndAppliesCliff() {
        ExitSimulator.SimulationResult beforeCliff = simulate(ExitSimulator.LeaverType.BAD_LEAVER,
                LocalDate.of(2024, 3, 1),
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("1000")),
                contributions);
        ExitSimulator.SimulationResult afterCliff = simulate(ExitSimulator.LeaverType.BAD_LEAVER,
                LocalDate.of(2024, 4, 1),
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("1000")),
                contributions);

        assertEquals(decimal("0.00"), beforeCliff.vestedRatio());
        assertEquals(decimal("50.00"), beforeCliff.exitValue());
        assertEquals(decimal("0.1250000000"), afterCliff.vestedRatio());
        assertEquals(decimal("50.00"), afterCliff.exitValue());
        assertEquals(decimal("100.00"), afterCliff.capitalReturned());
        assertEquals(decimal("50.00"), afterCliff.ipReturnedToVault());
        assertEquals(ExitSimulator.Scheme.HYBRID, afterCliff.recommendedScheme());
    }

    @Test
    void comparesAllSchemesAndKeepsTotalSharesAtOneHundredPercent() {
        ExitSimulator.SimulationResult result = simulate(ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE,
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("0")), contributions);

        assertEquals(List.of(ExitSimulator.Scheme.REDISTRIBUTION, ExitSimulator.Scheme.CASH_BUYOUT,
                        ExitSimulator.Scheme.HYBRID),
                result.scenarios().stream().map(ExitSimulator.ScenarioResult::scheme).toList());
        assertEquals(decimal("0.00"), result.scenarios().get(0).cashPayment());
        assertEquals(decimal("270.00"), result.scenarios().get(1).cashPayment());
        assertEquals(decimal("135.00"), result.scenarios().get(2).cashPayment());
        assertTrue(result.scenarios().get(0).cashEligible());
        assertFalse(result.scenarios().get(1).cashEligible());
        assertFalse(result.scenarios().get(2).cashEligible());
        for (ExitSimulator.ScenarioResult scenario : result.scenarios()) {
            assertEquals(decimal("100.00"), scenario.shares().stream()
                    .map(ExitSimulator.MemberShare::sharePercent).reduce(BigDecimal.ZERO, BigDecimal::add));
            assertEquals(decimal("0.00"), scenario.shares().getFirst().sharePercent());
        }
        assertEquals(ExitSimulator.Scheme.REDISTRIBUTION, result.recommendedScheme());
        assertEquals(3, result.recommendationReasons().size());
    }

    @Test
    void choosesGoodLeaverScenarioBySmallestMaximumChangeAndBadLeaverByCashRules() {
        ExitSimulator.SimulationResult goodWithCash = simulate(ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE,
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("1000")), contributions);
        ExitSimulator.SimulationResult badWithoutCapital = simulate(ExitSimulator.LeaverType.BAD_LEAVER, EXIT_DATE,
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("0")),
                List.of(contributions.get(0), contributions.get(3), contributions.get(4)));
        ExitSimulator.SimulationResult badWithoutCash = simulate(ExitSimulator.LeaverType.BAD_LEAVER, EXIT_DATE,
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("20")), contributions);

        assertEquals(ExitSimulator.Scheme.REDISTRIBUTION, goodWithCash.recommendedScheme());
        assertTrue(goodWithCash.recommendationReasons().stream().anyMatch(reason -> reason.contains("perubahan")));
        assertEquals(ExitSimulator.Scheme.REDISTRIBUTION, badWithoutCapital.recommendedScheme());
        assertEquals(ExitSimulator.Scheme.REDISTRIBUTION, badWithoutCash.recommendedScheme());
        assertTrue(badWithoutCash.recommendationReasons().getFirst().contains("Kas tidak cukup"));
    }

    @Test
    void ignoresUnverifiedContributionsAndSupportsFutureOfFirstVerifiedContribution() {
        List<Contribution> onlyPending = List.of(
                item(10, 1, ContributionType.CAPITAL, null, "999", "2025-01-01", ContributionStatus.PENDING),
                contributions.get(3), contributions.get(4));
        ExitSimulator.SimulationResult result = simulate(ExitSimulator.LeaverType.GOOD_LEAVER,
                LocalDate.of(2024, 1, 1),
                new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("0")), onlyPending);

        assertEquals(0, result.monthsWorked());
        assertEquals(decimal("0.00"), result.weightedValue());
        assertEquals(decimal("0.00"), result.exitValue());
    }

    @Test
    void acceptsReorderedRolesAndRejectsMissingLeaverRole() {
        List<MemberRole> reorderedRoles = java.util.Arrays.asList(null, roles.get(1), roles.get(2), roles.get(0));
        ExitSimulator.SimulationResult result = simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members,
                reorderedRoles, contributions);
        assertEquals(decimal("270.00"), result.weightedValue());

        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members,
                List.of(roles.get(1), roles.get(2)), contributions));
    }

    @Test
    void rejectsInputsThatCannotBeSimulatedSafely() {
        assertThrows(IllegalArgumentException.class, () -> new ExitSimulator(null));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(null, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members, roles,
                contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, null,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members, roles,
                contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver, null, EXIT_DATE,
                new ExitSimulator.ExitParams(), members, roles, contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, null, new ExitSimulator.ExitParams(), members, roles,
                contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, null, members, roles, contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), null, roles,
                contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members, null,
                contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members, roles,
                null));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault(null), leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members, roles,
                contributions));
        assertInvalidParams(new ExitSimulator.ExitParams(0, 0, decimal("1"), decimal("0.5"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, -1, decimal("1"), decimal("0.5"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(3, 4, decimal("1"), decimal("0.5"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, null, decimal("0.5"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, decimal("-0.01"), decimal("0.5"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, decimal("1.01"), decimal("0.5"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, decimal("1"), null, decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("-0.01"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("1.01"), decimal("0")));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), null));
        assertInvalidParams(new ExitSimulator.ExitParams(24, 3, decimal("1"), decimal("0.5"), decimal("-1")));
    }

    @Test
    void rejectsInvalidMemberAndContributionRelationshipsAndNoRedistributionWeight() {
        assertInvalidMembers(List.of(new VaultMember(4, 2, "Wrong vault", null, 1)));
        assertInvalidMembers(List.of(leaver, leaver));
        assertInvalidMembers(java.util.Arrays.asList(leaver, null));
        assertInvalidMembers(List.of(leaver, member(2, 2, VaultMemberStatus.LEFT)));
        assertInvalidMembers(List.of(leaver, member(2, 99, VaultMemberStatus.ACTIVE),
                member(3, 3, VaultMemberStatus.ACTIVE)));

        assertInvalidContributions(java.util.Arrays.asList(contributions.get(0), null));
        assertInvalidContributions(List.of(new Contribution(20, 1, 1, null, EXIT_DATE, null, null,
                null, null, ContributionStatus.VERIFIED, LocalDateTime.now())));
        assertInvalidContributions(List.of(new Contribution(20, 1, 1, ContributionType.CAPITAL, null, null,
                decimal("10"), null, null, ContributionStatus.VERIFIED, LocalDateTime.now())));
        assertInvalidContributions(List.of(new Contribution(20, 2, 1, ContributionType.CAPITAL,
                LocalDate.of(2024, 1, 1), null, decimal("1"), null, null, ContributionStatus.VERIFIED,
                LocalDateTime.now())));
        assertInvalidContributions(List.of(item(20, 99, ContributionType.CAPITAL, null, "1",
                "2024-01-01", ContributionStatus.VERIFIED)));
        assertThrows(IllegalArgumentException.class, () -> simulate(ExitSimulator.LeaverType.GOOD_LEAVER,
                EXIT_DATE, new ExitSimulator.ExitParams(), List.of(
                        item(30, 1, ContributionType.CAPITAL, null, "100", "2024-01-01",
                                ContributionStatus.VERIFIED))));
        assertThrows(IllegalArgumentException.class, () -> {
            VaultMember inactive = member(1, 1, VaultMemberStatus.LEFT);
            simulator.simulate(vault, inactive, ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE,
                    new ExitSimulator.ExitParams(), members, roles, contributions);
        });
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault,
                new VaultMember(1, 2, "Wrong vault", null, 1), ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE,
                new ExitSimulator.ExitParams(), members, roles, contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(),
                List.of(member(1, 1, VaultMemberStatus.LEFT), members.get(1), members.get(2)), roles, contributions));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(),
                members.subList(1, members.size()), roles,
                List.of(contributions.get(3), contributions.get(4))));
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members,
                List.of(role(2, "10"), role(3, "10")), contributions));
    }

    @Test
    void includesAlreadyLeftMembersAtZeroAndRejectsExitWhenOnlyMemberRemains() {
        List<VaultMember> withLeftMember = List.of(leaver, members.get(1), members.get(2),
                member(4, 4, VaultMemberStatus.LEFT));
        List<MemberRole> withLeftRole = new ArrayList<>(roles);
        withLeftRole.add(role(4, "10"));
        List<Contribution> withLeftContribution = new ArrayList<>(contributions);
        withLeftContribution.add(item(6, 4, ContributionType.CAPITAL, null, "1000", "2024-01-01",
                ContributionStatus.VERIFIED));
        ExitSimulator.SimulationResult result = simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(),
                withLeftMember, withLeftRole, withLeftContribution);

        assertEquals(decimal("0.00"), result.scenarios().getFirst().shares().getLast().sharePercent());
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(),
                List.of(leaver), roles,
                List.of(item(30, 1, ContributionType.CAPITAL, null, "100", "2024-01-01",
                        ContributionStatus.VERIFIED))));
    }

    private void assertInvalidParams(ExitSimulator.ExitParams params) {
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, params, members, roles, contributions));
    }

    private void assertInvalidMembers(List<VaultMember> invalidMembers) {
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), invalidMembers,
                roles, contributions));
    }

    private void assertInvalidContributions(List<Contribution> invalidContributions) {
        assertThrows(IllegalArgumentException.class, () -> simulator.simulate(vault, leaver,
                ExitSimulator.LeaverType.GOOD_LEAVER, EXIT_DATE, new ExitSimulator.ExitParams(), members,
                roles, invalidContributions));
    }

    private ExitSimulator.SimulationResult simulate(ExitSimulator.LeaverType type, LocalDate date,
                                                    ExitSimulator.ExitParams params,
                                                    List<Contribution> items) {
        return simulator.simulate(vault, leaver, type, date, params, members, roles, items);
    }

    private static Vault vault(RiskWeights weights) {
        return new Vault(1, 10, "Vault", null, VaultStatus.DRAFT, decimal("10"), decimal("1000"), 1,
                LocalDateTime.of(2024, 1, 1, 0, 0), weights);
    }

    private static VaultMember member(int id, int roleId, VaultMemberStatus status) {
        return new VaultMember(id, 1, "Member " + id, null, roleId, status);
    }

    private static MemberRole role(int id, String hourlyRate) {
        return new MemberRole(id, 1, "Role " + id, decimal(hourlyRate));
    }

    private static Contribution item(int id, int memberId, ContributionType type, String hours, String amount,
                                     String date, ContributionStatus status) {
        return new Contribution(id, 1, memberId, type, LocalDate.parse(date),
                hours == null ? null : decimal(hours), amount == null ? null : decimal(amount), null, null,
                status, LocalDateTime.of(2024, 1, 1, 0, 0));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
