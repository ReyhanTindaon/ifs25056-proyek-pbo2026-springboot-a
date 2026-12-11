package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FairnessAnalyzerTests {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);
    private final FairnessAnalyzer analyzer = new FairnessAnalyzer(CLOCK);

    @Test
    void appliesStrictHourlyEntryBoundariesAtSixteenAndTwentyFour() {
        List<VaultMember> members = List.of(member(1), member(2), member(3), member(4));
        List<Contribution> contributions = List.of(
                item(1, 1, ContributionType.HOURS, TODAY, "16", null),
                item(2, 2, ContributionType.HOURS, TODAY, "16.01", null),
                item(3, 3, ContributionType.HOURS, TODAY, "24", null),
                item(4, 4, ContributionType.HOURS, TODAY, "24.01", null));

        List<FairnessAnalyzer.Finding> findings = analyze(contributions, members).findings();

        assertEquals(0, count(findings, "HOURS_OVER_16", 1));
        assertEquals(1, count(findings, "HOURS_OVER_16", 2));
        assertEquals(1, count(findings, "HOURS_OVER_16", 3));
        assertEquals(0, count(findings, "HOURS_OVER_24", 3));
        assertEquals(1, count(findings, "HOURS_OVER_24", 4));
        assertEquals(0, count(findings, "HOURS_OVER_16", 4));
    }

    @Test
    void detectsMemberHourLimitAcrossInclusiveDateRange() {
        List<Contribution> contributions = List.of(
                item(1, 1, ContributionType.HOURS, TODAY, "9", null),
                item(2, 1, ContributionType.HOURS, TODAY.plusDays(1), "24", null),
                item(3, 1, ContributionType.HOURS, TODAY.plusDays(2), "15.01", null));

        List<FairnessAnalyzer.Finding> findings = analyze(contributions, List.of(member(1))).findings();

        assertEquals(3, count(findings, "MEMBER_HOURS_LIMIT"));
        assertEquals(1, count(findings, "HOURS_OVER_16"));
    }

    @Test
    void detectsImplicitRatesAboveAndBelowRoleRateThreshold() {
        List<VaultMember> members = List.of(member(1), member(2));
        List<Contribution> contributions = List.of(
                item(1, 1, ContributionType.CAPITAL, TODAY, "1", "30.01"),
                item(2, 2, ContributionType.IP, TODAY, "1", "2.99"));

        List<FairnessAnalyzer.Finding> findings = analyze(contributions, members).findings();

        assertEquals(2, count(findings, "IMPLICIT_RATE_OUTLIER"));
        assertEquals(List.of(1, 2), findings.stream().map(FairnessAnalyzer.Finding::memberId).toList());
    }

    @Test
    void ignoresImplicitRatesAtTheExactThresholdAndWhenValuesAreMissingOrInvalid() {
        List<VaultMember> members = List.of(member(1), member(2), member(3), member(4), member(6),
                new VaultMember(5, 1, "Member 5", null, 2));
        List<Contribution> contributions = List.of(
                item(1, 1, ContributionType.CAPITAL, TODAY, "1", "3"),
                item(2, 2, ContributionType.CAPITAL, TODAY, "1", "30"),
                item(3, 3, ContributionType.CAPITAL, TODAY, null, null),
                item(4, 4, ContributionType.IP, TODAY, "0", "0"),
                item(5, 5, ContributionType.IP, TODAY, "1", "1"),
                item(6, 6, ContributionType.CAPITAL, TODAY, "1", "0"));
        List<MemberRole> roles = List.of(role(), new MemberRole(2, 1, "Zero rate", BigDecimal.ZERO));

        List<FairnessAnalyzer.Finding> findings = analyzer.analyze(contributions, members, roles).findings();

        assertEquals(0, count(findings, "IMPLICIT_RATE_OUTLIER"));
        assertEquals(3, count(findings, "NON_POSITIVE_VALUE"));
    }

    @Test
    void detectsCapitalAndIpOutliersOnlyWhenAtLeastThreeComparableEntriesExist() {
        List<VaultMember> members = List.of(member(1), member(2), member(3), member(4), member(5), member(6));
        List<Contribution> twoCapital = List.of(
                item(1, 1, ContributionType.CAPITAL, TODAY, null, "10"),
                item(2, 2, ContributionType.CAPITAL, TODAY, null, "1000"));
        assertEquals(0, count(analyze(twoCapital, members).findings(), "CAPITAL_IP_OVER_MEDIAN"));

        List<Contribution> enough = List.of(
                item(3, 1, ContributionType.CAPITAL, TODAY, null, "10"),
                item(4, 2, ContributionType.CAPITAL, TODAY, null, "20"),
                item(5, 3, ContributionType.CAPITAL, TODAY, null, "30"),
                item(9, 1, ContributionType.CAPITAL, TODAY, null, "1000"),
                item(6, 4, ContributionType.IP, TODAY, null, "2"),
                item(7, 5, ContributionType.IP, TODAY, null, "3"),
                item(8, 6, ContributionType.IP, TODAY, null, "100"));

        List<FairnessAnalyzer.Finding> findings = analyze(enough, members).findings();

        assertEquals(List.of(9, 8), findings.stream()
                .filter(finding -> finding.ruleCode().equals("CAPITAL_IP_OVER_MEDIAN"))
                .map(FairnessAnalyzer.Finding::contributionId).toList());

        List<Contribution> nonPositiveMedian = List.of(
                item(10, 1, ContributionType.IP, TODAY, null, "-3"),
                item(11, 2, ContributionType.IP, TODAY, null, "-2"),
                item(12, 3, ContributionType.IP, TODAY, null, "-1"),
                item(13, 4, ContributionType.IP, TODAY, null, "100"));
        assertEquals(0, count(analyze(nonPositiveMedian, members).findings(), "CAPITAL_IP_OVER_MEDIAN"));
    }

    @Test
    void detectsFutureAndNonPositiveValuesAndDuplicateEntries() {
        List<VaultMember> members = List.of(member(1), member(2), member(3));
        List<Contribution> contributions = List.of(
                item(1, 1, ContributionType.HOURS, TODAY.plusDays(1), "2", null),
                item(2, 2, ContributionType.CAPITAL, TODAY, null, "0"),
                item(3, 3, ContributionType.IP, TODAY, null, "-1"),
                item(4, 1, ContributionType.HOURS, TODAY, "5", null),
                item(5, 1, ContributionType.HOURS, TODAY, "5.00", null));

        List<FairnessAnalyzer.Finding> findings = analyze(contributions, members).findings();

        assertEquals(1, count(findings, "FUTURE_DATE"));
        assertEquals(2, count(findings, "NON_POSITIVE_VALUE"));
        assertEquals(2, count(findings, "DUPLICATE_ENTRY"));
        assertTrue(findings.stream().filter(finding -> finding.severity() == FairnessAnalyzer.Severity.CRITICAL)
                .allMatch(finding -> finding.ruleCode().equals("FUTURE_DATE")
                        || finding.ruleCode().equals("NON_POSITIVE_VALUE")));
    }

    @Test
    void findingsAreSortedBySeverityAndScoreCannotFallBelowZero() {
        List<Contribution> contributions = new ArrayList<>();
        List<VaultMember> members = new ArrayList<>();
        for (int id = 1; id <= 8; id++) {
            members.add(member(id));
            contributions.add(item(id, id, ContributionType.HOURS, TODAY.plusDays(1), "25", null));
        }
        contributions.add(item(9, 1, ContributionType.HOURS, TODAY, "25", null));
        contributions.add(item(10, 1, ContributionType.HOURS, TODAY, "25", null));

        FairnessAnalyzer.AnalysisResult result = analyze(contributions, members);

        assertEquals(0, result.score());
        assertTrue(result.findings().getFirst().severity() == FairnessAnalyzer.Severity.CRITICAL);
        assertTrue(result.findings().getLast().severity() == FairnessAnalyzer.Severity.WARNING);
        assertTrue(result.findings().stream().map(FairnessAnalyzer.Finding::severity)
                .toList().equals(result.findings().stream().map(FairnessAnalyzer.Finding::severity)
                        .sorted().toList()));
    }

    @Test
    void acceptsNormalValuesAndReportsStableScore() {
        FairnessAnalyzer.AnalysisResult result = analyze(List.of(
                item(1, 1, ContributionType.HOURS, TODAY, "8", null),
                item(2, 2, ContributionType.CAPITAL, TODAY, null, "100")), List.of(member(1), member(2)));

        assertTrue(result.findings().isEmpty());
        assertEquals(100, result.score());
        assertEquals(2, FairnessAnalyzer.Severity.INFO.penalty());
    }

    @Test
    void skipsNullValuesWhenAnalyzingMediansAndDuplicateKeys() {
        List<Contribution> contributions = List.of(
                item(1, 1, ContributionType.CAPITAL, TODAY, null, null),
                item(2, 2, ContributionType.CAPITAL, TODAY, null, "10"),
                item(3, 3, ContributionType.CAPITAL, TODAY, null, "20"),
                item(4, 1, ContributionType.HOURS, TODAY, null, null));

        FairnessAnalyzer.AnalysisResult result = analyze(contributions, List.of(member(1), member(2), member(3)));

        assertEquals(2, count(result.findings(), "NON_POSITIVE_VALUE"));
        assertEquals(0, count(result.findings(), "DUPLICATE_ENTRY"));
        assertEquals(0, count(result.findings(), "CAPITAL_IP_OVER_MEDIAN"));
    }

    @Test
    void rejectsMalformedAnalyzerInputsAndCrossVaultRelationships() {
        assertThrows(IllegalArgumentException.class, () -> new FairnessAnalyzer(null));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(null, List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(List.of(), null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(List.of(), List.of(), null));
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.analyze(List.of(), Collections.singletonList(null), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.analyze(List.of(), List.of(member(1), member(1)), List.of(role())));
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.analyze(List.of(), List.of(member(1)), Collections.singletonList(null)));
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.analyze(List.of(), List.of(member(1)), List.of(role(), role())));
        assertThrows(IllegalArgumentException.class,
                () -> analyzer.analyze(Collections.singletonList(null), List.of(member(1)), List.of(role())));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                List.of(new Contribution(1, 1, 1, null, TODAY, null, null, null, null,
                        ContributionStatus.PENDING, LocalDateTime.now(CLOCK))), List.of(member(1)), List.of(role())));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                List.of(new Contribution(1, 1, 1, ContributionType.HOURS, null, BigDecimal.ONE, null, null,
                        null, ContributionStatus.PENDING, LocalDateTime.now(CLOCK))), List.of(member(1)), List.of(role())));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                List.of(item(1, 99, ContributionType.HOURS, TODAY, "1", null)), List.of(member(1)), List.of(role())));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                List.of(item(1, 1, ContributionType.HOURS, TODAY, "1", null)),
                List.of(new VaultMember(1, 2, "wrong vault", null, 1)), List.of(role())));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                List.of(item(1, 1, ContributionType.HOURS, TODAY, "1", null)),
                List.of(member(1)), List.of(new MemberRole(1, 2, "wrong vault", BigDecimal.TEN))));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                List.of(item(1, 1, ContributionType.HOURS, TODAY, "1", null)),
                List.of(new VaultMember(1, 1, "missing role", null, 99)), List.of(role())));
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(
                Collections.singletonList(item(1, 1, ContributionType.HOURS, TODAY, "1", null)),
                List.of(member(1)), List.of()));
    }

    private FairnessAnalyzer.AnalysisResult analyze(List<Contribution> contributions, List<VaultMember> members) {
        return analyzer.analyze(contributions, members, List.of(role()));
    }

    private static int count(List<FairnessAnalyzer.Finding> findings, String code) {
        return (int) findings.stream().filter(finding -> finding.ruleCode().equals(code)).count();
    }

    private static int count(List<FairnessAnalyzer.Finding> findings, String code, int memberId) {
        return (int) findings.stream().filter(finding -> finding.ruleCode().equals(code)
                && finding.memberId() == memberId).count();
    }

    private static VaultMember member(int id) {
        return new VaultMember(id, 1, "Member " + id, null, 1);
    }

    private static MemberRole role() {
        return new MemberRole(1, 1, "Role", new BigDecimal("10"));
    }

    private static Contribution item(int id, int memberId, ContributionType type, LocalDate date,
                                     String hours, String amount) {
        return new Contribution(id, 1, memberId, type, date, parse(hours), parse(amount), null, null,
                ContributionStatus.PENDING, LocalDateTime.of(2026, 12, 1, 10, 0));
    }

    private static BigDecimal parse(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}
