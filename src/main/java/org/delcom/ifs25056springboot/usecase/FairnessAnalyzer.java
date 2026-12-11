package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class FairnessAnalyzer {
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal SIXTEEN = new BigDecimal("16");
    private static final BigDecimal TWENTY_FOUR = new BigDecimal("24");
    private static final BigDecimal THREE = new BigDecimal("3");
    private static final BigDecimal FIVE = new BigDecimal("5");
    private static final BigDecimal TENTH = new BigDecimal("0.3");
    private final Clock clock;

    public FairnessAnalyzer(Clock clock) {
        if (clock == null) {
            throw new IllegalArgumentException("Clock wajib diisi");
        }
        this.clock = clock;
    }

    public AnalysisResult analyze(List<Contribution> contributions, List<VaultMember> members,
                                  List<MemberRole> roles) {
        if (contributions == null || members == null || roles == null) {
            throw new IllegalArgumentException("Kontribusi, anggota, dan peran wajib diisi");
        }
        Map<Integer, VaultMember> membersById = new HashMap<>();
        for (VaultMember member : members) {
            if (member == null || membersById.putIfAbsent(member.getId(), member) != null) {
                throw new IllegalArgumentException("Daftar anggota tidak valid");
            }
        }
        Map<Integer, MemberRole> rolesById = new HashMap<>();
        for (MemberRole role : roles) {
            if (role == null || rolesById.putIfAbsent(role.getId(), role) != null) {
                throw new IllegalArgumentException("Daftar peran tidak valid");
            }
        }

        List<Contribution> checked = new ArrayList<>(contributions);
        for (Contribution contribution : checked) {
            if (contribution == null || contribution.getType() == null || contribution.getDate() == null) {
                throw new IllegalArgumentException("Data kontribusi tidak valid");
            }
            VaultMember member = membersById.get(contribution.getMemberId());
            if (member == null || member.getVaultId() != contribution.getVaultId()) {
                throw new IllegalArgumentException("Kontribusi tidak sesuai dengan anggota kapsul");
            }
            MemberRole role = rolesById.get(member.getRoleId());
            if (role == null || role.getVaultId() != member.getVaultId()) {
                throw new IllegalArgumentException("Peran anggota tidak ditemukan di kapsul");
            }
        }

        List<Finding> findings = new ArrayList<>();
        LocalDate today = LocalDate.now(clock);
        Map<Integer, List<Contribution>> byMember = new HashMap<>();
        Map<DuplicateKey, List<Contribution>> duplicates = new HashMap<>();
        for (Contribution contribution : checked) {
            VaultMember member = membersById.get(contribution.getMemberId());
            MemberRole role = rolesById.get(member.getRoleId());
            BigDecimal value = valueOf(contribution);
            byMember.computeIfAbsent(member.getId(), ignored -> new ArrayList<>()).add(contribution);

            if (contribution.getDate().isAfter(today)) {
                add(findings, Severity.CRITICAL, "FUTURE_DATE", contribution,
                        "Tanggal kontribusi berada di masa depan.");
            }
            if (value == null || value.signum() <= 0) {
                add(findings, Severity.CRITICAL, "NON_POSITIVE_VALUE", contribution,
                        "Nilai kontribusi harus lebih besar dari nol.");
            }
            if (contribution.getType() == ContributionType.HOURS) {
                BigDecimal hours = contribution.getHours() == null ? ZERO : contribution.getHours();
                if (hours.compareTo(TWENTY_FOUR) > 0) {
                    add(findings, Severity.CRITICAL, "HOURS_OVER_24", contribution,
                            "Kontribusi melebihi 24 jam dalam satu entri.");
                } else if (hours.compareTo(SIXTEEN) > 0) {
                    add(findings, Severity.WARNING, "HOURS_OVER_16", contribution,
                            "Kontribusi melebihi 16 jam dalam satu entri.");
                }
            }
            checkImplicitRate(findings, contribution, role);
            if (value != null) {
                DuplicateKey key = new DuplicateKey(contribution.getMemberId(), contribution.getType(),
                        contribution.getDate(), value.stripTrailingZeros());
                duplicates.computeIfAbsent(key, ignored -> new ArrayList<>()).add(contribution);
            }
        }

        addMemberHourFindings(findings, byMember);
        addMedianFindings(findings, checked);
        addDuplicateFindings(findings, duplicates);
        findings.sort(Comparator.comparing(Finding::severity)
                .thenComparingInt(Finding::memberId)
                .thenComparingInt(Finding::contributionId)
                .thenComparing(Finding::ruleCode));
        int score = Math.max(0, 100 - findings.stream().mapToInt(finding -> finding.severity().penalty()).sum());
        return new AnalysisResult(score, List.copyOf(findings));
    }

    private static void checkImplicitRate(List<Finding> findings, Contribution contribution, MemberRole role) {
        BigDecimal hours = contribution.getHours();
        BigDecimal value = contribution.getAmount();
        BigDecimal standardRate = role.getHourlyRate();
        if (hours == null || hours.signum() <= 0 || value == null || value.signum() <= 0
                || standardRate.signum() <= 0) {
            return;
        }
        BigDecimal standardValue = standardRate.multiply(hours);
        if (value.compareTo(standardValue.multiply(THREE)) > 0
                || value.compareTo(standardValue.multiply(TENTH)) < 0) {
            add(findings, Severity.WARNING, "IMPLICIT_RATE_OUTLIER", contribution,
                    "Tarif implisit kontribusi jauh dari tarif standar peran.");
        }
    }

    private static void addMemberHourFindings(List<Finding> findings,
                                              Map<Integer, List<Contribution>> byMember) {
        for (List<Contribution> memberContributions : byMember.values()) {
            List<Contribution> hourEntries = memberContributions.stream()
                    .filter(item -> item.getType() == ContributionType.HOURS).toList();
            if (hourEntries.isEmpty()) {
                continue;
            }
            LocalDate earliest = hourEntries.stream().map(Contribution::getDate).min(LocalDate::compareTo)
                    .orElseThrow();
            LocalDate latest = hourEntries.stream().map(Contribution::getDate).max(LocalDate::compareTo)
                    .orElseThrow();
            long days = ChronoUnit.DAYS.between(earliest, latest) + 1;
            BigDecimal totalHours = hourEntries.stream().map(Contribution::getHours)
                    .filter(value -> value != null).reduce(ZERO, BigDecimal::add);
            if (totalHours.compareTo(SIXTEEN.multiply(BigDecimal.valueOf(days))) > 0) {
                for (Contribution contribution : hourEntries) {
                    add(findings, Severity.CRITICAL, "MEMBER_HOURS_LIMIT", contribution,
                            "Total jam anggota pada rentang tanggal ini melebihi batas 16 jam per hari.");
                }
            }
        }
    }

    private static void addMedianFindings(List<Finding> findings, List<Contribution> contributions) {
        for (ContributionType type : List.of(ContributionType.CAPITAL, ContributionType.IP)) {
            List<BigDecimal> values = contributions.stream()
                    .filter(item -> item.getType() == type && item.getAmount() != null)
                    .map(Contribution::getAmount).sorted().toList();
            if (values.size() < 3) {
                continue;
            }
            BigDecimal median = values.size() % 2 == 1
                    ? values.get(values.size() / 2)
                    : values.get(values.size() / 2 - 1).add(values.get(values.size() / 2))
                    .divide(new BigDecimal("2"));
            if (median.signum() <= 0) {
                continue;
            }
            BigDecimal limit = median.multiply(FIVE);
            for (Contribution contribution : contributions) {
                if (contribution.getType() == type && contribution.getAmount() != null
                        && contribution.getAmount().compareTo(limit) > 0) {
                    add(findings, Severity.WARNING, "CAPITAL_IP_OVER_MEDIAN", contribution,
                            "Nilai kontribusi lebih dari lima kali median kontribusi sejenis di kapsul.");
                }
            }
        }
    }

    private static void addDuplicateFindings(List<Finding> findings,
                                             Map<DuplicateKey, List<Contribution>> duplicates) {
        for (List<Contribution> entries : duplicates.values()) {
            if (entries.size() > 1) {
                for (Contribution contribution : entries) {
                    add(findings, Severity.WARNING, "DUPLICATE_ENTRY", contribution,
                            "Kontribusi ini duplikat untuk anggota, jenis, tanggal, dan nilai yang sama.");
                }
            }
        }
    }

    private static BigDecimal valueOf(Contribution contribution) {
        return contribution.getType() == ContributionType.HOURS
                ? contribution.getHours() : contribution.getAmount();
    }

    private static void add(List<Finding> findings, Severity severity, String ruleCode,
                            Contribution contribution, String message) {
        findings.add(new Finding(severity, ruleCode, contribution.getMemberId(), contribution.getId(), message));
    }

    public enum Severity {
        CRITICAL(20),
        WARNING(8),
        INFO(2);

        private final int penalty;

        Severity(int penalty) {
            this.penalty = penalty;
        }

        public int penalty() {
            return penalty;
        }
    }

    public record Finding(Severity severity, String ruleCode, int memberId, int contributionId, String message) { }

    public record AnalysisResult(int score, List<Finding> findings) { }

    private record DuplicateKey(int memberId, ContributionType type, LocalDate date, BigDecimal value) { }
}
