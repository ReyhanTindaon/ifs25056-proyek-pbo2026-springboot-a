package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.usecase.EquityCalculator;
import org.delcom.ifs25056springboot.usecase.ReleaseUseCase;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleaseUseCaseTests {
    private static final Instant START = Instant.parse("2026-12-11T00:00:00Z");
    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 11, 0, 0);

    private InMemoryUserRepository users;
    private InMemoryVaultRepository vaults;
    private InMemoryVaultMemberRepository members;
    private InMemoryMemberRoleRepository roles;
    private InMemoryContributionRepository contributions;
    private InMemoryVaultMessageRepository messages;
    private InMemoryVaultGuardianApprovalRepository approvals;
    private InMemoryVaultShareSnapshotRepository snapshots;
    private VaultUseCase vaultUseCase;
    private ReleaseUseCase releaseUseCase;
    private MutableClock clock;
    private User owner;
    private User other;
    private User admin;
    private int vaultId;
    private int firstGuardian;
    private int secondGuardian;
    private int regularMember;

    @BeforeEach
    void setUp() {
        initialize(new InMemoryVaultRepository());
    }

    @Test
    void dateConditionReleasesAtBoundaryAndCreatesStableSnapshotOnlyOnce() {
        setConditionAndSeal(ReleaseCondition.date(T0.plusMinutes(5)));
        assertTrue(releaseUseCase.evaluate(T0.plusMinutes(4).withSecond(59)).isEmpty());
        assertEquals(List.of(vaultId), releaseUseCase.evaluate(T0.plusMinutes(5)));

        Vault released = vaults.findById(vaultId).orElseThrow();
        assertEquals(VaultStatus.RELEASED, released.getStatus());
        assertEquals(T0.plusMinutes(5), released.getReleasedAt());
        assertEquals("Dirilis", releaseUseCase.statusLabel(vaultId, owner));
        assertEquals("Pesan dan snapshot porsi telah dirilis.", releaseUseCase.progressText(vaultId, owner, T0));
        assertPercentagesSumToOneHundred(releaseUseCase.listSnapshots(vaultId, owner));
        assertTrue(releaseUseCase.evaluate(T0.plusDays(1)).isEmpty());
        assertEquals(3, snapshots.findByVaultId(vaultId).size());
    }

    @Test
    void inactivityReleasesOnlyAfterStrictDeadline() {
        setConditionAndSeal(ReleaseCondition.inactivity(2));
        assertTrue(releaseUseCase.evaluate(T0.plusDays(1)).isEmpty());
        assertTrue(releaseUseCase.evaluate(T0.plusDays(2)).isEmpty());
        assertEquals(List.of(vaultId), releaseUseCase.evaluate(T0.plusDays(2).plusNanos(1)));
    }

    @Test
    void ownerCheckInResetsInactivityDeadline() {
        setConditionAndSeal(ReleaseCondition.inactivity(2));
        assertThrows(EntityNotFoundException.class, () -> releaseUseCase.checkIn(vaultId, other));
        clock.set(START.plusSeconds(86400));
        releaseUseCase.checkIn(vaultId, owner);
        assertEquals(T0.plusDays(1), vaults.findById(vaultId).orElseThrow().getLastCheckIn());
        assertTrue(releaseUseCase.evaluate(T0.plusDays(3)).isEmpty());
        assertEquals(List.of(vaultId), releaseUseCase.evaluate(T0.plusDays(3).plusSeconds(1)));
        assertThrows(ValidationException.class, () -> releaseUseCase.checkIn(vaultId, owner));
    }

    @Test
    void guardianThresholdRequiresDistinctActiveGuardians() {
        releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.guardianApproval(2));
        seal();
        releaseUseCase.approve(vaultId, owner, firstGuardian);
        assertEquals(1, releaseUseCase.listApprovals(vaultId, owner).size());
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, firstGuardian));
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, regularMember));
        assertTrue(releaseUseCase.evaluate(T0).isEmpty());
        releaseUseCase.approve(vaultId, owner, secondGuardian);
        assertEquals(List.of(vaultId), releaseUseCase.evaluate(T0));
    }

    @Test
    void validatesConditionsActorsAndSealingStateTransitions() {
        assertThrows(ValidationException.class, () -> releaseUseCase.setCondition(vaultId, owner, null));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.date(null)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.DATE, T0, 1, null)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.DATE, T0, null, 1)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.INACTIVITY, null, null, null)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.inactivity(0)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.inactivity(366)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.INACTIVITY, null, 2, 1)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.INACTIVITY, T0, 2, null)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.GUARDIAN_APPROVAL, null, 1, 1)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.GUARDIAN_APPROVAL, T0, null, 1)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.guardianApproval(0)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(ReleaseCondition.Type.GUARDIAN_APPROVAL, null, null, null)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.guardianApproval(3)));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner,
                        new ReleaseCondition(null, null, null, null)));
        assertThrows(ValidationException.class, () -> vaultUseCase.seal(vaultId, owner));
        releaseUseCase.setCondition(vaultId, admin, ReleaseCondition.date(T0));
        seal();
        assertEquals("Tersegel", releaseUseCase.statusLabel(vaultId, owner));
        assertTrue(releaseUseCase.progressText(vaultId, owner, T0).contains("tercapai"));
        assertTrue(releaseUseCase.progressText(vaultId, owner, T0.plusSeconds(1)).contains("tercapai"));
        assertThrows(ValidationException.class,
                () -> releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.date(T0.plusDays(1))));
        assertThrows(EntityNotFoundException.class, () -> releaseUseCase.cancel(vaultId, other));
        assertEquals(VaultStatus.CANCELLED, releaseUseCase.cancel(vaultId, owner).getStatus());
        assertEquals("Dibatalkan", releaseUseCase.statusLabel(vaultId, owner));
        assertTrue(releaseUseCase.evaluate(T0.plusDays(4)).isEmpty());
        assertThrows(ValidationException.class, () -> releaseUseCase.cancel(vaultId, owner));
    }

    @Test
    void inactivityCheckInAndGuardianApprovalRequireMatchingConditionAndSealedVault() {
        assertThrows(ValidationException.class, () -> releaseUseCase.checkIn(vaultId, owner));
        assertThrows(EntityNotFoundException.class, () -> releaseUseCase.checkIn(vaultId, admin));
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, firstGuardian));
        releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.date(T0.plusDays(1)));
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, firstGuardian));
        seal();
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, firstGuardian));
        assertThrows(ValidationException.class, () -> releaseUseCase.checkIn(vaultId, owner));
        assertThrows(EntityNotFoundException.class, () -> releaseUseCase.cancel(vaultId, admin));
    }

    @Test
    void evaluatesWithClockAndHandlesGuardianRoleAndMalformedSealedConditions() {
        int executorRole = vaultUseCase.createRole(vaultId, owner, "Executor", BigDecimal.ZERO).getId();
        int executorId = vaultUseCase.createMember(vaultId, owner, "Executor", null, executorRole).getId();
        releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.guardianApproval(2));
        seal();
        assertEquals("0 dari 2 persetujuan wali", releaseUseCase.progressText(vaultId, owner, T0));
        vaultUseCase.markMemberLeft(vaultId, secondGuardian, owner);
        assertEquals(2, releaseUseCase.listGuardians(vaultId, owner).size());
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, regularMember));
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, secondGuardian));
        releaseUseCase.approve(vaultId, owner, firstGuardian);
        releaseUseCase.approve(vaultId, owner, executorId);
        assertEquals(List.of(vaultId), releaseUseCase.evaluate());

        Vault malformed = vaults.findById(vaultId).orElseThrow().copy();
        malformed.changeStatus(VaultStatus.SEALED);
        malformed.setReleaseCondition(null);
        vaults.update(malformed);
        assertTrue(releaseUseCase.evaluate(T0).isEmpty());
        assertEquals("Kondisi rilis kapsul belum tersedia.", releaseUseCase.progressText(vaultId, owner, T0));
        assertThrows(ValidationException.class, () -> releaseUseCase.checkIn(vaultId, owner));
        assertThrows(ValidationException.class, () -> releaseUseCase.approve(vaultId, owner, firstGuardian));
        malformed.setReleaseCondition(ReleaseCondition.date(null));
        vaults.update(malformed);
        assertTrue(releaseUseCase.evaluate(T0).isEmpty());
        Vault missingCheckIn = new Vault(malformed.getId(), malformed.getUserId(), malformed.getName(),
                malformed.getDescription(), VaultStatus.SEALED, malformed.getRoyaltyPoolPercent(),
                malformed.getRoyaltyRevenue(), malformed.getRequiredApprovals(), malformed.getCreatedAt(),
                malformed.getRiskWeights(), ReleaseCondition.inactivity(1), null, null);
        vaults.update(missingCheckIn);
        assertTrue(releaseUseCase.evaluate(T0).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> releaseUseCase.evaluate(null));
    }

    @Test
    void filtersOutNonGuardianAndCoversExecutorGuardianMatching() {
        MemberRole executor = vaultUseCase.createRole(vaultId, owner, "Executor", BigDecimal.ZERO);
        int executorId = vaultUseCase.createMember(vaultId, owner, "Executor", null, executor.getId()).getId();
        releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.guardianApproval(1));
        seal();
        assertEquals(3, releaseUseCase.listGuardians(vaultId, owner).size());
        releaseUseCase.approve(vaultId, owner, executorId);
        assertEquals(1, releaseUseCase.listApprovals(vaultId, owner).size());
    }

    @Test
    void vaultReleaseFailuresAreLoggedWithoutBlockingOtherSealedVaults() {
        FailingReleaseVaultRepository failureVaults = new FailingReleaseVaultRepository();
        initialize(failureVaults);
        int failingId = vaultId;
        setConditionAndSeal(ReleaseCondition.date(T0.plusDays(1)));
        int successId = createSecondVaultWithDateCondition();
        failureVaults.failReleaseFor = failingId;

        assertEquals(Set.of(successId), Set.copyOf(releaseUseCase.evaluate(T0.plusDays(2))));
        assertEquals(VaultStatus.SEALED, failureVaults.findById(failingId).orElseThrow().getStatus());
        assertEquals(VaultStatus.RELEASED, failureVaults.findById(successId).orElseThrow().getStatus());
    }

    @Test
    void reportsProgressForDraftDateGuardianReleasedAndCancelledStates() {
        assertEquals("Draf", releaseUseCase.statusLabel(vaultId, owner));
        assertEquals("Atur kondisi rilis sebelum menyegel kapsul.",
                releaseUseCase.progressText(vaultId, owner, T0));
        releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.date(T0.plusDays(1)));
        assertTrue(releaseUseCase.progressText(vaultId, owner, T0).contains("Jadwal rilis"));
        releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.guardianApproval(1));
        assertEquals("0 dari 1 persetujuan wali", releaseUseCase.progressText(vaultId, owner, T0));
        releaseUseCase.setCondition(vaultId, owner, ReleaseCondition.inactivity(1));
        assertEquals("Check-in dimulai saat kapsul disegel.",
                releaseUseCase.progressText(vaultId, owner, T0));
        seal();
        String checkInProgress = releaseUseCase.progressText(vaultId, owner, T0);
        assertTrue(checkInProgress.contains("Batas check-in"), checkInProgress);
        assertEquals(2, releaseUseCase.listGuardians(vaultId, owner).size());
        releaseUseCase.cancel(vaultId, owner);
        assertEquals("Kapsul ini telah dibatalkan.", releaseUseCase.progressText(vaultId, owner, T0));
    }

    private void initialize(InMemoryVaultRepository vaultRepository) {
        users = new InMemoryUserRepository();
        owner = users.saveNew("owner", "hash", "Owner", Role.USER);
        other = users.saveNew("other", "hash", "Other", Role.USER);
        admin = users.saveNew("admin", "hash", "Admin", Role.ADMIN);
        vaults = vaultRepository;
        members = new InMemoryVaultMemberRepository();
        roles = new InMemoryMemberRoleRepository();
        contributions = new InMemoryContributionRepository();
        messages = new InMemoryVaultMessageRepository();
        approvals = new InMemoryVaultGuardianApprovalRepository();
        snapshots = new InMemoryVaultShareSnapshotRepository();
        clock = new MutableClock(START);
        vaultUseCase = new VaultUseCase(vaults, roles, members, messages, users, clock);
        Vault vault = vaultUseCase.createVault(owner, "Release test", null);
        vaultId = vault.getId();
        int standardRole = vaultUseCase.createRole(vaultId, owner, "Founder", new BigDecimal("100")).getId();
        int guardianRole = vaultUseCase.createRole(vaultId, owner, "Wali", BigDecimal.ZERO).getId();
        int first = vaultUseCase.createMember(vaultId, owner, "Founder", null, standardRole).getId();
        firstGuardian = vaultUseCase.createMember(vaultId, owner, "Guardian 1", null, guardianRole).getId();
        secondGuardian = vaultUseCase.createMember(vaultId, owner, "Guardian 2", null, guardianRole).getId();
        regularMember = first;
        contributions.saveNew(new Contribution(0, vaultId, first, ContributionType.HOURS,
                LocalDate.of(2026, 12, 10), new BigDecimal("10"), null, "Hours", null,
                ContributionStatus.VERIFIED, T0));
        messages.saveNew(new VaultMessage(0, vaultId, null, "Message", "ciphertext", T0));
        releaseUseCase = new ReleaseUseCase(vaults, members, roles, contributions, approvals, snapshots,
                vaultUseCase, new EquityCalculator(), clock);
    }

    private void setConditionAndSeal(ReleaseCondition condition) {
        releaseUseCase.setCondition(vaultId, owner, condition);
        seal();
    }

    private void seal() {
        vaultUseCase.seal(vaultId, owner);
    }

    private int createSecondVaultWithDateCondition() {
        Vault second = vaultUseCase.createVault(owner, "Second release test", null);
        int roleId = vaultUseCase.createRole(second.getId(), owner, "Founder", BigDecimal.ZERO).getId();
        vaultUseCase.createMember(second.getId(), owner, "Founder 2", null, roleId);
        messages.saveNew(new VaultMessage(0, second.getId(), null, "Message 2", "ciphertext", T0));
        releaseUseCase.setCondition(second.getId(), owner, ReleaseCondition.date(T0.plusDays(1)));
        vaultUseCase.seal(second.getId(), owner);
        return second.getId();
    }

    private static void assertPercentagesSumToOneHundred(List<VaultShareSnapshot> rows) {
        BigDecimal sum = rows.stream().map(VaultShareSnapshot::percent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("100.00"), sum);
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void set(Instant instant) {
            this.instant = instant;
        }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return instant; }
    }

    private static final class FailingReleaseVaultRepository extends InMemoryVaultRepository {
        private int failReleaseFor = -1;

        @Override
        public void update(Vault vault) {
            if (vault.getId() == failReleaseFor && vault.getStatus() == VaultStatus.RELEASED) {
                throw new IllegalStateException("simulated vault update error");
            }
            super.update(vault);
        }
    }
}
