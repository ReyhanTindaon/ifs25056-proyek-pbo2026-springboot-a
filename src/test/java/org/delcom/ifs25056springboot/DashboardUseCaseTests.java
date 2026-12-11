package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionReviewRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.adapter.storage.FileStorage;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.DashboardUseCase;
import org.delcom.ifs25056springboot.usecase.EquityCalculator;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.ReleaseUseCase;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardUseCaseTests {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 11, 0, 0);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-11T00:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path tempDir;

    private InMemoryUserRepository users;
    private InMemoryVaultRepository vaults;
    private InMemoryMemberRoleRepository roles;
    private InMemoryVaultMemberRepository members;
    private InMemoryContributionRepository contributions;
    private InMemoryVaultShareSnapshotRepository snapshots;
    private VaultUseCase vaultUseCase;
    private DashboardUseCase dashboard;
    private User owner;
    private User other;
    private User admin;
    private int vaultId;
    private int firstMember;
    private int secondMember;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        owner = users.saveNew("owner-" + UUID.randomUUID(), "hash", "Owner", Role.USER);
        other = users.saveNew("other-" + UUID.randomUUID(), "hash", "Other", Role.USER);
        admin = users.saveNew("admin-" + UUID.randomUUID(), "hash", "Admin", Role.ADMIN);
        vaults = new InMemoryVaultRepository();
        roles = new InMemoryMemberRoleRepository();
        members = new InMemoryVaultMemberRepository();
        contributions = new InMemoryContributionRepository();
        snapshots = new InMemoryVaultShareSnapshotRepository();
        InMemoryContributionReviewRepository reviews = new InMemoryContributionReviewRepository();
        InMemoryVaultMessageRepository messages = new InMemoryVaultMessageRepository();
        vaultUseCase = new VaultUseCase(vaults, roles, members, messages, users, CLOCK);
        Vault vault = vaultUseCase.createVault(owner, "Dashboard sample", null);
        vaultId = vault.getId();
        int firstRole = vaultUseCase.createRole(vaultId, owner, "Developer", new BigDecimal("100")).getId();
        int secondRole = vaultUseCase.createRole(vaultId, owner, "Artist", new BigDecimal("200")).getId();
        firstMember = vaultUseCase.createMember(vaultId, owner, "Ayu", null, firstRole).getId();
        secondMember = vaultUseCase.createMember(vaultId, owner, "Bima", null, secondRole).getId();

        ContributionUseCase contributionUseCase = new ContributionUseCase(contributions, reviews, vaultUseCase,
                members, roles, new FileStorage(tempDir), CLOCK, new EquityCalculator());
        ReleaseUseCase releaseUseCase = new ReleaseUseCase(vaults, members, roles, contributions,
                new InMemoryVaultGuardianApprovalRepository(), snapshots, vaultUseCase, new EquityCalculator(), CLOCK);
        dashboard = new DashboardUseCase(vaultUseCase, contributionUseCase, new FairnessAnalyzer(CLOCK),
                releaseUseCase, CLOCK);
    }

    @Test
    void emptyVaultHasZeroTotalsAndZeroSharesWithoutDivision() {
        DashboardUseCase.VaultDashboard result = dashboard.vault(vaultId, owner);
        assertEquals(2, result.memberCount());
        assertEquals(new BigDecimal("0.00"), result.verifiedWeightedTotal());
        assertEquals(new BigDecimal("0.00"), result.pendingWeightedTotal());
        assertEquals(100, result.fairnessScore());
        assertEquals(0, result.contributionCounts().get(ContributionStatus.PENDING));
        assertEquals(0, result.contributionCounts().get(ContributionStatus.VERIFIED));
        assertEquals(0, result.contributionCounts().get(ContributionStatus.REJECTED));
        assertEquals(new BigDecimal("0.00"), result.members().getFirst().sharePercent());
        assertEquals(new BigDecimal("0.00"), result.members().get(1).verifiedWeightedValue());
        assertEquals("Developer", result.members().getFirst().roleName());
        assertEquals(new BigDecimal("0.00"), result.members().getFirst().verifiedHours());
        assertEquals(new BigDecimal("0.00"), result.members().getFirst().royaltyEstimate());
        assertEquals(new BigDecimal("0.00"), result.royaltyPoolPercent());
        assertEquals(new BigDecimal("0.00"), result.royaltyRevenue());
        assertNotNull(result.riskWeights());
        assertTrue(result.findings().isEmpty());
        assertEquals(0, result.members().getFirst().pendingContributionCount());
        assertEquals("Belum diatur", result.releaseCondition());
        assertEquals("Atur kondisi rilis sebelum menyegel kapsul.", result.releaseProgress());
    }

    @Test
    void aggregatesWeightedVerifiedPendingAndAllStatusesThenUsesReleasedSnapshot() {
        save(ContributionType.HOURS, firstMember, ContributionStatus.VERIFIED, "2", null);
        save(ContributionType.HOURS, firstMember, ContributionStatus.PENDING, "1", null);
        save(ContributionType.CAPITAL, secondMember, ContributionStatus.PENDING, null, "10");
        save(ContributionType.IP, secondMember, ContributionStatus.PENDING, null, "20");
        save(ContributionType.CAPITAL, secondMember, ContributionStatus.REJECTED, null, "1");

        DashboardUseCase.VaultDashboard calculated = dashboard.vault(vaultId, owner);
        assertEquals(new BigDecimal("200.00"), calculated.verifiedWeightedTotal());
        assertEquals(new BigDecimal("155.00"), calculated.pendingWeightedTotal());
        assertEquals(3, calculated.contributionCounts().get(ContributionStatus.PENDING));
        assertEquals(1, calculated.contributionCounts().get(ContributionStatus.VERIFIED));
        assertEquals(1, calculated.contributionCounts().get(ContributionStatus.REJECTED));
        assertEquals(new BigDecimal("100.00"), calculated.members().getFirst().sharePercent());
        assertEquals(new BigDecimal("200.00"), calculated.members().getFirst().verifiedWeightedValue());
        assertEquals("Developer", calculated.members().getFirst().roleName());
        assertEquals(new BigDecimal("2.00"), calculated.members().getFirst().verifiedHours());
        assertEquals(new BigDecimal("0.00"), calculated.members().getFirst().verifiedCapital());
        assertEquals(new BigDecimal("0.00"), calculated.members().getFirst().verifiedIp());
        assertEquals(1, calculated.members().getFirst().pendingContributionCount());
        assertEquals(new BigDecimal("0.00"), calculated.members().get(1).sharePercent());
        DashboardUseCase.DashboardData global = dashboard.global(owner);
        assertEquals(1, global.summary().vaultCount());
        assertEquals(new BigDecimal("200.00"), global.summary().verifiedWeightedTotal());
        assertEquals(new BigDecimal("155.00"), global.summary().pendingWeightedTotal());
        assertEquals("Dashboard sample", global.vaults().getFirst().name());

        Vault released = vaults.findById(vaultId).orElseThrow();
        released.changeStatus(VaultStatus.RELEASED);
        released.setReleaseCondition(ReleaseCondition.date(NOW));
        vaults.update(released);
        snapshots.replaceForVault(vaultId, List.of(
                new VaultShareSnapshot(vaultId, firstMember, new BigDecimal("31.25"), NOW),
                new VaultShareSnapshot(vaultId, secondMember, new BigDecimal("68.75"), NOW)));
        DashboardUseCase.VaultDashboard finalDashboard = dashboard.vault(vaultId, owner);
        assertEquals(new BigDecimal("31.25"), finalDashboard.members().getFirst().sharePercent());
        assertEquals(new BigDecimal("68.75"), finalDashboard.members().get(1).sharePercent());
        assertEquals("Tanggal: " + NOW, finalDashboard.releaseCondition());
        assertEquals("Dirilis", dashboardStatus(finalDashboard));
    }

    @Test
    void globalSummaryRespectsOwnershipAndAdminAccess() {
        Vault anotherVault = vaultUseCase.createVault(other, "Other's vault", null);
        anotherVault.changeStatus(VaultStatus.SEALED);
        vaults.update(anotherVault);
        Vault released = vaults.findById(vaultId).orElseThrow();
        released.changeStatus(VaultStatus.RELEASED);
        vaults.update(released);

        DashboardUseCase.DashboardData ownerView = dashboard.global(owner);
        assertEquals(1, ownerView.summary().vaultCount());
        assertEquals(1, ownerView.summary().releasedVaultCount());
        assertEquals(0, ownerView.summary().sealedVaultCount());
        assertEquals(1, dashboard.global(other).summary().vaultCount());
        DashboardUseCase.DashboardData adminView = dashboard.global(admin);
        assertEquals(2, adminView.summary().vaultCount());
        assertEquals(1, adminView.summary().releasedVaultCount());
        assertEquals(1, adminView.summary().sealedVaultCount());
        assertThrows(EntityNotFoundException.class, () -> dashboard.vault(anotherVault.getId(), owner));
        assertThrows(ValidationException.class, () -> dashboard.global(null));
    }

    @Test
    void presentsEveryReleaseConditionKind() {
        Vault vault = vaults.findById(vaultId).orElseThrow();
        vault.setReleaseCondition(ReleaseCondition.inactivity(3));
        vaults.update(vault);
        assertEquals("Ketidakaktifan: 3 hari", dashboard.vault(vaultId, owner).releaseCondition());
        vault.setReleaseCondition(ReleaseCondition.guardianApproval(2));
        vaults.update(vault);
        assertEquals("Persetujuan wali: 2", dashboard.vault(vaultId, owner).releaseCondition());
    }

    private void save(ContributionType type, int memberId, ContributionStatus status, String hours, String amount) {
        contributions.saveNew(new Contribution(0, vaultId, memberId, type, TODAY.minusDays(1),
                hours == null ? null : new BigDecimal(hours), amount == null ? null : new BigDecimal(amount),
                null, null, status, NOW));
    }

    private static String dashboardStatus(DashboardUseCase.VaultDashboard dashboard) {
        return switch (dashboard.status()) {
            case DRAFT -> "Draf";
            case SEALED -> "Tersegel";
            case RELEASED -> "Dirilis";
            case CANCELLED -> "Dibatalkan";
        };
    }
}
