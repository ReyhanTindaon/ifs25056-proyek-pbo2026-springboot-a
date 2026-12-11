package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ExitSimulator {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal HALF = new BigDecimal("0.5");

    private final EquityCalculator calculator;

    public ExitSimulator(EquityCalculator calculator) {
        if (calculator == null) {
            throw new IllegalArgumentException("EquityCalculator wajib diisi");
        }
        this.calculator = calculator;
    }

    public SimulationResult simulate(Vault vault, VaultMember leaver, LeaverType leaverType, LocalDate exitDate,
                                     ExitParams params, List<VaultMember> members, List<MemberRole> roles,
                                     List<Contribution> contributions) {
        validate(vault, leaver, leaverType, exitDate, params, members, roles, contributions);
        List<VaultMember> allMembers = new ArrayList<>(members);
        if (allMembers.stream().anyMatch(member -> member == null)) {
            throw new IllegalArgumentException("Daftar anggota kapsul tidak valid");
        }
        allMembers.sort(Comparator.comparingInt(VaultMember::getId));
        Map<Integer, VaultMember> membersById = new HashMap<>();
        for (VaultMember member : allMembers) {
            if (member.getVaultId() != vault.getId()
                    || membersById.putIfAbsent(member.getId(), member) != null) {
                throw new IllegalArgumentException("Daftar anggota kapsul tidak valid");
            }
        }
        VaultMember selectedLeaver = membersById.get(leaver.getId());
        if (leaver.getVaultId() != vault.getId() || selectedLeaver == null
                || leaver.getStatus() != VaultMemberStatus.ACTIVE
                || selectedLeaver.getStatus() != VaultMemberStatus.ACTIVE) {
            throw new IllegalArgumentException("Anggota yang keluar harus anggota aktif kapsul");
        }
        for (Contribution contribution : contributions) {
            if (contribution == null || contribution.getType() == null || contribution.getDate() == null
                    || contribution.getVaultId() != vault.getId() || !membersById.containsKey(contribution.getMemberId())) {
                throw new IllegalArgumentException("Daftar kontribusi kapsul tidak valid");
            }
        }
        MemberRole leaverRole = roles.stream().filter(item -> item != null && item.getId() == selectedLeaver.getRoleId())
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Peran anggota keluar tidak ditemukan"));

        List<VaultMember> activeMembers = allMembers.stream()
                .filter(member -> member.getStatus() == VaultMemberStatus.ACTIVE).toList();
        List<VaultMember> remainingMembers = activeMembers.stream()
                .filter(member -> member.getId() != selectedLeaver.getId()).toList();
        if (remainingMembers.isEmpty()) {
            throw new IllegalArgumentException("Simulasi memerlukan minimal satu anggota aktif yang tersisa");
        }

        List<EquityCalculator.Allocation> currentAllocations = calculateShares(
                activeMembers, roles, contributions, vault.getRiskWeights());
        Map<Integer, BigDecimal> currentShares = shareMap(currentAllocations);
        BigDecimal remainingShareTotal = remainingMembers.stream()
                .map(member -> currentShares.getOrDefault(member.getId(), ZERO))
                .reduce(ZERO, BigDecimal::add);
        if (remainingShareTotal.signum() <= 0) {
            throw new IllegalArgumentException("Simulasi tidak dapat membagi porsi: anggota tersisa belum memiliki porsi");
        }

        long monthsWorked = firstVerifiedDate(selectedLeaver, contributions)
                .map(date -> Math.max(0, ChronoUnit.MONTHS.between(date, exitDate))).orElse(0L);
        BigDecimal vestedRatio = vestedRatio(monthsWorked, leaverType, params);
        BigDecimal weightedValue = weightedValue(selectedLeaver, leaverRole, contributions, vault.getRiskWeights());
        BigDecimal capitalReturned = capitalValue(selectedLeaver, contributions);
        BigDecimal returnedIpValue = ipValue(selectedLeaver, contributions);
        BigDecimal exitValue = leaverType == LeaverType.GOOD_LEAVER
                ? weightedValue.multiply(vestedRatio).multiply(params.goodLeaverFactor())
                : capitalReturned.multiply(params.badLeaverFactor());
        exitValue = money(exitValue);

        List<EquityCalculator.WeightedMember> redistributionWeights = remainingMembers.stream()
                .map(member -> new EquityCalculator.WeightedMember(member.getId(), currentShares.get(member.getId())))
                .toList();
        Map<Integer, BigDecimal> redistributionShares = shareMap(calculator.calculate(
                redistributionWeights, ZERO, ZERO));
        List<EquityCalculator.Allocation> buyoutAllocations = calculateShares(
                remainingMembers, roles, contributions, vault.getRiskWeights());
        Map<Integer, BigDecimal> buyoutShares = shareMap(buyoutAllocations);

        List<ScenarioResult> scenarios = List.of(
                scenario(Scheme.REDISTRIBUTION, ZERO, redistributionShares, currentShares, allMembers,
                        params.cashAvailable()),
                scenario(Scheme.CASH_BUYOUT, exitValue, buyoutShares, currentShares, allMembers,
                        params.cashAvailable()),
                scenario(Scheme.HYBRID, money(exitValue.multiply(HALF)), redistributionShares, currentShares,
                        allMembers, params.cashAvailable()));
        Recommendation recommendation = recommend(scenarios, leaverType, capitalReturned);
        return new SimulationResult(monthsWorked, vestedRatio, weightedValue, capitalReturned, returnedIpValue,
                exitValue, scenarios, recommendation.scheme(), recommendation.reasons());
    }

    private List<EquityCalculator.Allocation> calculateShares(List<VaultMember> members, List<MemberRole> roles,
                                                               List<Contribution> contributions, RiskWeights weights) {
        return calculator.calculate(members, roles, contributions, weights, ZERO, ZERO);
    }

    private static void validate(Vault vault, VaultMember leaver, LeaverType leaverType, LocalDate exitDate,
                                 ExitParams params, List<VaultMember> members, List<MemberRole> roles,
                                 List<Contribution> contributions) {
        if (vault == null || leaver == null || leaverType == null || exitDate == null || params == null
                || members == null || roles == null || contributions == null || vault.getRiskWeights() == null) {
            throw new IllegalArgumentException("Data simulasi keluar anggota wajib diisi");
        }
        if (params.vestingMonths() <= 0 || params.cliffMonths() < 0
                || params.cliffMonths() > params.vestingMonths()) {
            throw new IllegalArgumentException("Parameter vesting atau cliff tidak valid");
        }
        if (params.goodLeaverFactor() == null || params.goodLeaverFactor().signum() < 0
                || params.goodLeaverFactor().compareTo(ONE) > 0
                || params.badLeaverFactor() == null || params.badLeaverFactor().signum() < 0
                || params.badLeaverFactor().compareTo(ONE) > 0 || params.cashAvailable() == null
                || params.cashAvailable().signum() < 0) {
            throw new IllegalArgumentException("Faktor leaver dan kas harus bernilai antara nol dan satu/kas nonnegatif");
        }
    }

    private static BigDecimal vestedRatio(long monthsWorked, LeaverType leaverType, ExitParams params) {
        if (leaverType == LeaverType.BAD_LEAVER && monthsWorked < params.cliffMonths()) {
            return ZERO;
        }
        if (monthsWorked >= params.vestingMonths()) {
            return ONE.setScale(10, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(monthsWorked)
                .divide(BigDecimal.valueOf(params.vestingMonths()), 10, RoundingMode.HALF_UP);
    }

    private static java.util.Optional<LocalDate> firstVerifiedDate(VaultMember member,
                                                                   List<Contribution> contributions) {
        return contributions.stream()
                .filter(item -> item.getMemberId() == member.getId()
                        && item.getStatus() == ContributionStatus.VERIFIED)
                .map(Contribution::getDate).min(LocalDate::compareTo);
    }

    private static BigDecimal weightedValue(VaultMember member, MemberRole role,
                                            List<Contribution> contributions, RiskWeights weights) {
        BigDecimal total = BigDecimal.ZERO;
        for (Contribution contribution : contributions) {
            if (contribution.getMemberId() != member.getId()
                    || contribution.getStatus() != ContributionStatus.VERIFIED) {
                continue;
            }
            BigDecimal weighted = switch (contribution.getType()) {
                case HOURS -> contribution.getHours().multiply(role.getHourlyRate()).multiply(weights.getHours());
                case CAPITAL -> contribution.getAmount().multiply(weights.getCapital());
                case IP -> contribution.getAmount().multiply(weights.getIp());
            };
            total = total.add(weighted);
        }
        return money(total);
    }

    private static BigDecimal capitalValue(VaultMember member, List<Contribution> contributions) {
        return money(contributions.stream()
                .filter(item -> item.getMemberId() == member.getId()
                        && item.getStatus() == ContributionStatus.VERIFIED
                        && item.getType() == ContributionType.CAPITAL)
                .map(Contribution::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static BigDecimal ipValue(VaultMember member, List<Contribution> contributions) {
        return money(contributions.stream()
                .filter(item -> item.getMemberId() == member.getId()
                        && item.getStatus() == ContributionStatus.VERIFIED
                        && item.getType() == ContributionType.IP)
                .map(Contribution::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static ScenarioResult scenario(Scheme scheme, BigDecimal payment, Map<Integer, BigDecimal> newShares,
                                           Map<Integer, BigDecimal> currentShares, List<VaultMember> allMembers,
                                           BigDecimal availableCash) {
        List<MemberShare> shares = new ArrayList<>();
        BigDecimal maxChange = ZERO;
        for (VaultMember member : allMembers) {
            BigDecimal share = newShares.getOrDefault(member.getId(), ZERO).setScale(2, RoundingMode.HALF_UP);
            shares.add(new MemberShare(member.getId(), member.getName(), share));
            if (member.getStatus() == VaultMemberStatus.ACTIVE) {
                BigDecimal change = share.subtract(currentShares.getOrDefault(member.getId(), ZERO)).abs();
                if (change.compareTo(maxChange) > 0) {
                    maxChange = change;
                }
            }
        }
        return new ScenarioResult(scheme, shares, money(payment), maxChange, availableCash.compareTo(payment) >= 0);
    }

    private static Recommendation recommend(List<ScenarioResult> scenarios, LeaverType leaverType,
                                            BigDecimal capitalReturned) {
        List<ScenarioResult> feasible = scenarios.stream().filter(ScenarioResult::cashEligible).toList();
        if (leaverType == LeaverType.BAD_LEAVER && capitalReturned.signum() > 0) {
            ScenarioResult hybrid = scenarios.stream().filter(item -> item.scheme() == Scheme.HYBRID)
                    .findFirst().orElseThrow();
            if (hybrid.cashEligible()) {
                return new Recommendation(Scheme.HYBRID,
                        List.of("Ada modal terverifikasi yang perlu dikembalikan.",
                                "Skema hibrida layak dengan kas tersedia."));
            }
            return new Recommendation(Scheme.REDISTRIBUTION,
                    List.of("Kas tidak cukup untuk skema hibrida.",
                            "Skema redistribusi tidak memerlukan pembayaran tunai."));
        }
        if (leaverType == LeaverType.BAD_LEAVER) {
            return new Recommendation(Scheme.REDISTRIBUTION,
                    List.of("Tidak ada modal terverifikasi yang harus dikembalikan.",
                            "Skema redistribusi diprioritaskan untuk BAD_LEAVER."));
        }
        ScenarioResult selected = feasible.stream().min(Comparator
                .comparing(ScenarioResult::maxShareChangePp)
                .thenComparing(ScenarioResult::cashPayment)
                .thenComparingInt(item -> item.scheme().ordinal())).orElseThrow();
        List<String> reasons = new ArrayList<>();
        if (feasible.size() < scenarios.size()) {
            reasons.add("Skema dengan pembayaran melebihi kas tersedia dikesampingkan.");
        }
        reasons.add("GOOD_LEAVER memilih perubahan porsi maksimum terkecil.");
        reasons.add("Jika perubahan sama, dipilih pembayaran tunai yang lebih kecil.");
        return new Recommendation(selected.scheme(), List.copyOf(reasons));
    }

    private static Map<Integer, BigDecimal> shareMap(List<EquityCalculator.Allocation> allocations) {
        Map<Integer, BigDecimal> result = new HashMap<>();
        for (EquityCalculator.Allocation allocation : allocations) {
            result.put(allocation.memberId(), allocation.sharePercent());
        }
        return result;
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public enum LeaverType {
        GOOD_LEAVER,
        BAD_LEAVER
    }

    public enum Scheme {
        REDISTRIBUTION,
        CASH_BUYOUT,
        HYBRID
    }

    public record ExitParams(int vestingMonths, int cliffMonths, BigDecimal goodLeaverFactor,
                             BigDecimal badLeaverFactor, BigDecimal cashAvailable) {
        public ExitParams() {
            this(24, 3, ONE, HALF, ZERO);
        }
    }

    public record MemberShare(int memberId, String memberName, BigDecimal sharePercent) { }

    public record ScenarioResult(Scheme scheme, List<MemberShare> shares, BigDecimal cashPayment,
                                 BigDecimal maxShareChangePp, boolean cashEligible) {
        public ScenarioResult {
            shares = List.copyOf(shares);
        }
    }

    public record SimulationResult(long monthsWorked, BigDecimal vestedRatio, BigDecimal weightedValue,
                                   BigDecimal capitalReturned, BigDecimal ipReturnedToVault,
                                   BigDecimal exitValue, List<ScenarioResult> scenarios,
                                   Scheme recommendedScheme, List<String> recommendationReasons) {
        public SimulationResult {
            scenarios = List.copyOf(scenarios);
            recommendationReasons = List.copyOf(recommendationReasons);
        }
    }

    private record Recommendation(Scheme scheme, List<String> reasons) { }
}
