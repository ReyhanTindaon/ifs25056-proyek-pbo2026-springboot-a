package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.usecase.EquityCalculator.Allocation;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer.Finding;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DashboardUseCase {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private final VaultUseCase vaultUseCase;
    private final ContributionUseCase contributionUseCase;
    private final FairnessAnalyzer fairnessAnalyzer;
    private final ReleaseUseCase releaseUseCase;
    private final Clock clock;

    public DashboardUseCase(VaultUseCase vaultUseCase, ContributionUseCase contributionUseCase,
                           FairnessAnalyzer fairnessAnalyzer, ReleaseUseCase releaseUseCase, Clock clock) {
        this.vaultUseCase = vaultUseCase;
        this.contributionUseCase = contributionUseCase;
        this.fairnessAnalyzer = fairnessAnalyzer;
        this.releaseUseCase = releaseUseCase;
        this.clock = clock;
    }

    public DashboardData global(User actor) {
        List<VaultDashboard> dashboards = vaultUseCase.listVaults(actor).stream()
                .map(vault -> vault(vault.getId(), actor))
                .toList();
        BigDecimal verified = dashboards.stream().map(VaultDashboard::verifiedWeightedTotal)
                .reduce(ZERO, BigDecimal::add);
        BigDecimal pending = dashboards.stream().map(VaultDashboard::pendingWeightedTotal)
                .reduce(ZERO, BigDecimal::add);
        int sealed = (int) dashboards.stream().filter(item -> item.status() == VaultStatus.SEALED).count();
        int released = (int) dashboards.stream().filter(item -> item.status() == VaultStatus.RELEASED).count();
        return new DashboardData(new GlobalSummary(dashboards.size(), money(verified), money(pending),
                sealed, released), dashboards);
    }

    public VaultDashboard vault(int vaultId, User actor) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        List<VaultMember> members = vaultUseCase.listMembers(vaultId, actor);
        List<MemberRole> roles = vaultUseCase.listRoles(vaultId, actor);
        List<Contribution> contributions = contributionUseCase.list(vaultId, actor, null, null, null);
        List<ContributionUseCase.MemberSummary> summaries =
                contributionUseCase.summarize(vaultId, actor, null, null, null);
        Map<Integer, BigDecimal> shares = new HashMap<>();
        Map<Integer, BigDecimal> royalties = new HashMap<>();
        if (vault.getStatus() == VaultStatus.RELEASED) {
            for (VaultShareSnapshot snapshot : releaseUseCase.listSnapshots(vaultId, actor)) {
                shares.put(snapshot.memberId(), snapshot.percent());
                royalties.put(snapshot.memberId(), royalty(vault, snapshot.percent()));
            }
        } else {
            for (Allocation allocation : contributionUseCase.calculateEquity(vaultId, actor)) {
                shares.put(allocation.memberId(), allocation.sharePercent());
                royalties.put(allocation.memberId(), allocation.royalty());
            }
        }

        Map<ContributionStatus, Integer> counts = new EnumMap<>(ContributionStatus.class);
        for (ContributionStatus status : ContributionStatus.values()) {
            counts.put(status, 0);
        }
        contributions.forEach(item -> counts.compute(item.getStatus(), (status, count) -> count + 1));

        Map<Integer, MemberRole> rolesById = new HashMap<>();
        roles.forEach(role -> rolesById.put(role.getId(), role));
        Map<Integer, VaultMember> membersById = new HashMap<>();
        members.forEach(member -> membersById.put(member.getId(), member));
        BigDecimal pendingWeighted = pendingWeightedValue(contributions, membersById, rolesById, vault);

        List<MemberDashboard> memberRows = new ArrayList<>();
        BigDecimal verifiedWeighted = ZERO;
        for (ContributionUseCase.MemberSummary summary : summaries) {
            VaultMember member = membersById.get(summary.memberId());
            BigDecimal weighted = summary.weightedValue();
            verifiedWeighted = verifiedWeighted.add(weighted);
            memberRows.add(new MemberDashboard(member.getId(), member.getName(), member.getStatus(),
                    rolesById.get(member.getRoleId()).getName(), summary.verifiedHours(), summary.verifiedCapital(),
                    summary.verifiedIp(), money(weighted), shares.getOrDefault(member.getId(), ZERO),
                    royalties.getOrDefault(member.getId(), royalty(vault, shares.getOrDefault(member.getId(), ZERO))),
                    summary.pendingCount()));
        }

        FairnessAnalyzer.AnalysisResult analysis = fairnessAnalyzer.analyze(contributions, members, roles);
        return new VaultDashboard(vault.getId(), vault.getName(), vault.getStatus(),
                releaseConditionLabel(vault.getReleaseCondition()), releaseUseCase.progressText(vaultId, actor,
                LocalDateTime.now(clock)), summaries.size(), Map.copyOf(counts), money(verifiedWeighted),
                money(pendingWeighted), analysis.score(), List.copyOf(memberRows), vault.getDescription(),
                vault.getRiskWeights(), vault.getRoyaltyPoolPercent(), vault.getRoyaltyRevenue(),
                analysis.findings());
    }

    private static BigDecimal pendingWeightedValue(List<Contribution> contributions,
                                                    Map<Integer, VaultMember> members,
                                                    Map<Integer, MemberRole> roles, Vault vault) {
        BigDecimal total = ZERO;
        for (Contribution contribution : contributions) {
            if (contribution.getStatus() != ContributionStatus.PENDING) {
                continue;
            }
            VaultMember member = members.get(contribution.getMemberId());
            MemberRole role = roles.get(member.getRoleId());
            BigDecimal weighted = switch (contribution.getType()) {
                case HOURS -> contribution.getHours().multiply(role.getHourlyRate())
                        .multiply(vault.getRiskWeights().getHours());
                case CAPITAL -> contribution.getAmount().multiply(vault.getRiskWeights().getCapital());
                case IP -> contribution.getAmount().multiply(vault.getRiskWeights().getIp());
            };
            total = total.add(weighted);
        }
        return money(total);
    }

    private static String releaseConditionLabel(ReleaseCondition condition) {
        if (condition == null) {
            return "Belum diatur";
        }
        return switch (condition.type()) {
            case DATE -> "Tanggal: " + condition.releaseAt();
            case INACTIVITY -> "Ketidakaktifan: " + condition.inactivityDays() + " hari";
            case GUARDIAN_APPROVAL -> "Persetujuan wali: " + condition.requiredApprovals();
        };
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal royalty(Vault vault, BigDecimal sharePercent) {
        return vault.getRoyaltyRevenue().multiply(vault.getRoyaltyPoolPercent()).multiply(sharePercent)
                .divide(new BigDecimal("10000"), 2, RoundingMode.HALF_UP);
    }

    public record DashboardData(GlobalSummary summary, List<VaultDashboard> vaults) { }

    public record GlobalSummary(int vaultCount, BigDecimal verifiedWeightedTotal, BigDecimal pendingWeightedTotal,
                                int sealedVaultCount, int releasedVaultCount) { }

    public record VaultDashboard(int vaultId, String name, VaultStatus status, String releaseCondition,
                                 String releaseProgress, int memberCount,
                                 Map<ContributionStatus, Integer> contributionCounts,
                                 BigDecimal verifiedWeightedTotal, BigDecimal pendingWeightedTotal,
                                 int fairnessScore, List<MemberDashboard> members, String description,
                                 RiskWeights riskWeights,
                                 BigDecimal royaltyPoolPercent, BigDecimal royaltyRevenue, List<Finding> findings) { }

    public record MemberDashboard(int memberId, String name, VaultMemberStatus status, String roleName,
                                  BigDecimal verifiedHours, BigDecimal verifiedCapital, BigDecimal verifiedIp,
                                  BigDecimal verifiedWeightedValue, BigDecimal sharePercent,
                                  BigDecimal royaltyEstimate, int pendingContributionCount) { }
}
