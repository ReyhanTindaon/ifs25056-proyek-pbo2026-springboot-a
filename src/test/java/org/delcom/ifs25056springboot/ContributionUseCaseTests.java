package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionReviewRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultRepository;
import org.delcom.ifs25056springboot.adapter.storage.FileStorage;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.EquityCalculator;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContributionUseCaseTests {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);

    @TempDir
    Path tempDir;

    private InMemoryUserRepository users;
    private InMemoryVaultRepository vaults;
    private InMemoryMemberRoleRepository roles;
    private InMemoryVaultMemberRepository members;
    private InMemoryContributionRepository contributions;
    private InMemoryContributionReviewRepository reviews;
    private InMemoryVaultMessageRepository messages;
    private VaultUseCase vaultUseCase;
    private ContributionUseCase useCase;
    private User actor;
    private int vaultId;
    private int memberOne;
    private int memberTwo;
    private int memberThree;
    private int hoursRole;
    private int capitalRole;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        actor = users.saveNew("owner-" + UUID.randomUUID(), "hash", "Owner", Role.USER);
        vaults = new InMemoryVaultRepository();
        roles = new InMemoryMemberRoleRepository();
        members = new InMemoryVaultMemberRepository();
        contributions = new InMemoryContributionRepository();
        reviews = new InMemoryContributionReviewRepository();
        messages = new InMemoryVaultMessageRepository();
        vaultUseCase = new VaultUseCase(vaults, roles, members, messages, users);
        var vault = vaultUseCase.createVault(actor, "Project", null);
        vaultId = vault.getId();
        hoursRole = vaultUseCase.createRole(vaultId, actor, "Developer", decimal("10")).getId();
        capitalRole = vaultUseCase.createRole(vaultId, actor, "Artist", decimal("20")).getId();
        memberOne = vaultUseCase.createMember(vaultId, actor, "Ayu", null, hoursRole).getId();
        memberTwo = vaultUseCase.createMember(vaultId, actor, "Bima", null, capitalRole).getId();
        memberThree = vaultUseCase.createMember(vaultId, actor, "Citra", null, capitalRole).getId();
        useCase = new ContributionUseCase(contributions, reviews, vaultUseCase, members, roles,
                new FileStorage(tempDir), CLOCK, new EquityCalculator());
    }

    @Test
    void recordsValidTypesFiltersListsAndManagesPendingEvidence() throws Exception {
        byte[] jpeg = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 1};
        Contribution hours = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "6.505", null, "Hours", jpeg, "image/jpeg"));
        assertEquals(new BigDecimal("6.51"), hours.getHours());
        assertEquals(TODAY, hours.getDate());
        assertEquals(ContributionStatus.PENDING, hours.getStatus());
        assertEquals(LocalDateTime.of(2026, 12, 10, 12, 0),
                useCase.get(vaultId, hours.getId(), actor).getCreatedAt());
        assertTrue(new FileStorage(tempDir).pathOf(hours.getEvidencePath()) != null);

        Contribution capital = useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.CAPITAL, TODAY.minusDays(1), null, "100.005", null, null, null));
        Contribution ip = useCase.record(vaultId, actor, memberThree,
                input(ContributionType.IP, TODAY, null, "50", "IP", null, null));
        int hoursId = hours.getId();
        assertEquals(new BigDecimal("100.01"), capital.getAmount());
        assertEquals(3, useCase.list(vaultId, actor, null, null, null).size());
        assertEquals(1, useCase.list(vaultId, actor, ContributionType.HOURS, null, null).size());
        assertEquals(1, useCase.list(vaultId, actor, null, ContributionStatus.PENDING, memberTwo).size());
        assertTrue(useCase.list(vaultId, actor, null, null, memberThree).stream()
                .anyMatch(item -> item.getId() == ip.getId()));

        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
        String oldEvidence = hours.getEvidencePath();
        hours = useCase.update(vaultId, hours.getId(), actor, memberOne,
                input(ContributionType.HOURS, TODAY, "7", null, "Updated", png, "image/png"));
        assertEquals("Updated", hours.getDescription());
        assertFalse(Files.exists(tempDir.resolve(oldEvidence)));
        String newEvidence = hours.getEvidencePath();
        useCase.delete(vaultId, hours.getId(), actor);
        assertFalse(Files.exists(tempDir.resolve(newEvidence)));
        byte[] replacementPng = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
        capital = useCase.update(vaultId, capital.getId(), actor, memberTwo,
                input(ContributionType.CAPITAL, TODAY, null, "100.005", null, replacementPng, "image/png"));
        assertTrue(Files.exists(tempDir.resolve(capital.getEvidencePath())));
        useCase.delete(vaultId, capital.getId(), actor);
        useCase.delete(vaultId, ip.getId(), actor);
        assertThrows(EntityNotFoundException.class, () -> useCase.get(vaultId, hoursId, actor));
    }

    @Test
    void validatesContributionInputMembershipAndFutureDate() {
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne, null));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(null, TODAY, null, null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, null, "1", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY.plusDays(1), "1", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, null, null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "0", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "0.001", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "24.01", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "1", "1", null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.CAPITAL, TODAY, null, null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.CAPITAL, TODAY, null, "0", null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.CAPITAL, TODAY, "1", "2", null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.IP, TODAY, null, "0.001", null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.IP, TODAY, null, "1", "x".repeat(2001), null, null)));
        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "1", null, null, new byte[] {1}, null)));
        assertThrows(EntityNotFoundException.class, () -> useCase.record(vaultId, actor, 999,
                input(ContributionType.HOURS, TODAY, "1", null, null, null, null)));
        User other = users.saveNew("other-" + UUID.randomUUID(), "hash", "Other", Role.USER);
        assertThrows(EntityNotFoundException.class, () -> useCase.list(vaultId, other, null, null, null));

        assertThrows(IllegalArgumentException.class, () -> useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "1", null, null, new byte[] {1, 2, 3}, "image/png")));
    }

    @Test
    void enforcesPendingOnlyEditsAndDeletesAndCorrectVaultScope() {
        Contribution item = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, null, null, null));
        var otherVault = vaultUseCase.createVault(actor, "Other", null);
        int otherRole = vaultUseCase.createRole(otherVault.getId(), actor, "Other role", decimal("1")).getId();
        int otherMember = vaultUseCase.createMember(otherVault.getId(), actor, "Other member", null, otherRole).getId();
        assertThrows(EntityNotFoundException.class, () -> useCase.get(999, item.getId(), actor));
        assertThrows(EntityNotFoundException.class, () -> useCase.get(vaultId, 999, actor));
        assertThrows(EntityNotFoundException.class, () -> useCase.get(otherVault.getId(), item.getId(), actor));
        assertThrows(EntityNotFoundException.class, () -> useCase.record(vaultId, actor, otherMember,
                input(ContributionType.HOURS, TODAY, "1", null, null, null, null)));
        assertThrows(EntityNotFoundException.class, () -> useCase.update(vaultId, 999, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "3", null, null, null, null)));
        assertThrows(EntityNotFoundException.class, () -> useCase.delete(vaultId, 999, actor));
        assertThrows(EntityNotFoundException.class, () -> useCase.list(vaultId, actor, null, null, 999));

        useCase.review(vaultId, item.getId(), actor, memberTwo, ReviewDecision.APPROVE, "approved");
        item.changeStatus(ContributionStatus.VERIFIED);
        contributions.update(item);
        assertThrows(ValidationException.class, () -> useCase.update(vaultId, item.getId(), actor, memberOne,
                input(ContributionType.HOURS, TODAY, "3", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.delete(vaultId, item.getId(), actor));
    }

    @Test
    void cleansUpEvidenceWhenRepositoryOperationsFail() throws Exception {
        byte[] jpeg = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 1};
        IContributionRepository failingSave = repositoryProxy(contributions, "saveNew");
        ContributionUseCase saveFailure = new ContributionUseCase(failingSave, reviews, vaultUseCase, members,
                roles, new FileStorage(tempDir), CLOCK, new EquityCalculator());
        assertThrows(IllegalStateException.class, () -> saveFailure.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "1", null, null, jpeg, "image/jpeg")));
        assertThrows(IllegalStateException.class, () -> saveFailure.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "1", null, null, null, null)));
        try (Stream<Path> files = Files.list(tempDir)) {
            assertEquals(0, files.count());
        }

        Contribution saved = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "1", null, null, jpeg, "image/jpeg"));
        IContributionRepository failingUpdate = repositoryProxy(contributions, "update");
        ContributionUseCase updateFailure = new ContributionUseCase(failingUpdate, reviews, vaultUseCase, members,
                roles, new FileStorage(tempDir), CLOCK, new EquityCalculator());
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
        assertThrows(IllegalStateException.class, () -> updateFailure.update(vaultId, saved.getId(), actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, null, png, "image/png")));
        assertTrue(Files.exists(tempDir.resolve(saved.getEvidencePath())));
        try (Stream<Path> files = Files.list(tempDir)) {
            assertEquals(1, files.count());
        }
        assertThrows(IllegalStateException.class, () -> updateFailure.update(vaultId, saved.getId(), actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, null, null, null)));
        assertTrue(Files.exists(tempDir.resolve(saved.getEvidencePath())));
        FileStorage samePathStorage = new FileStorage(tempDir) {
            @Override
            public String save(byte[] data, String contentType) {
                return saved.getEvidencePath();
            }
        };
        ContributionUseCase samePathUseCase = new ContributionUseCase(contributions, reviews, vaultUseCase,
                members, roles, samePathStorage, CLOCK, new EquityCalculator());
        samePathUseCase.update(vaultId, saved.getId(), actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, null, jpeg, "image/jpeg"));
        assertTrue(Files.exists(tempDir.resolve(saved.getEvidencePath())));
        useCase.update(vaultId, saved.getId(), actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, "", null, null));
        assertTrue(Files.exists(tempDir.resolve(saved.getEvidencePath())));
    }

    @Test
    void reviewsEnforceSelfDuplicateThresholdRejectionAndAudit() {
        var vault = vaultUseCase.updateVault(vaultId, actor, "Project", null,
                org.delcom.ifs25056springboot.domain.entity.VaultStatus.DRAFT, 2);
        assertEquals(2, vault.getRequiredApprovals());
        Contribution approved = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, null, null, null));
        assertThrows(ValidationException.class, () -> useCase.review(vaultId, approved.getId(), actor,
                memberOne, ReviewDecision.APPROVE, null));
        assertThrows(EntityNotFoundException.class, () -> useCase.review(vaultId, approved.getId(), actor,
                999, ReviewDecision.APPROVE, null));
        assertThrows(ValidationException.class, () -> useCase.review(vaultId, approved.getId(), actor,
                memberTwo, null, null));
        var firstReview = useCase.review(vaultId, approved.getId(), actor, memberTwo,
                ReviewDecision.APPROVE, "looks good");
        assertEquals(ReviewDecision.APPROVE, firstReview.getDecision());
        assertEquals(ContributionStatus.PENDING, useCase.get(vaultId, approved.getId(), actor).getStatus());
        assertThrows(ValidationException.class, () -> useCase.review(vaultId, approved.getId(), actor,
                memberTwo, ReviewDecision.APPROVE, null));
        var secondReview = useCase.review(vaultId, approved.getId(), actor, memberThree,
                ReviewDecision.APPROVE, "confirmed");
        assertEquals(ReviewDecision.APPROVE, secondReview.getDecision());
        assertEquals(ContributionStatus.VERIFIED, useCase.get(vaultId, approved.getId(), actor).getStatus());
        assertEquals(2, useCase.auditTrail(vaultId, approved.getId(), actor).size());
        assertThrows(ValidationException.class, () -> useCase.review(vaultId, approved.getId(), actor,
                memberTwo, ReviewDecision.REJECT, null));

        Contribution rejected = useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.IP, TODAY, null, "100", null, null, null));
        useCase.review(vaultId, rejected.getId(), actor, memberOne, ReviewDecision.REJECT, "not supported");
        assertEquals(ContributionStatus.REJECTED, useCase.get(vaultId, rejected.getId(), actor).getStatus());
        assertThrows(ValidationException.class, () -> useCase.review(vaultId, rejected.getId(), actor,
                memberThree, ReviewDecision.APPROVE, null));
        assertEquals(1, useCase.auditTrail(vaultId, rejected.getId(), actor).size());

        Contribution mixedReviews = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "1", null, null, null, null));
        reviews.saveNew(new org.delcom.ifs25056springboot.domain.entity.ContributionReview(0,
                mixedReviews.getId(), memberTwo, ReviewDecision.REJECT, "legacy decision",
                LocalDateTime.now(CLOCK)));
        vaultUseCase.updateVault(vaultId, actor, "Project", null,
                org.delcom.ifs25056springboot.domain.entity.VaultStatus.DRAFT, 1);
        useCase.review(vaultId, mixedReviews.getId(), actor, memberThree, ReviewDecision.APPROVE, "   ");
        assertEquals(ContributionStatus.VERIFIED, useCase.get(vaultId, mixedReviews.getId(), actor).getStatus());
        assertEquals(2, useCase.auditTrail(vaultId, mixedReviews.getId(), actor).size());
    }

    @Test
    void sealingPreventsFurtherContributionChanges() {
        Contribution pending = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, null, null, null));
        var vault = vaultUseCase.getVault(vaultId, actor);
        vault.setReleaseCondition(ReleaseCondition.date(LocalDateTime.now().plusDays(1)));
        vaults.update(vault);
        messages.saveNew(new VaultMessage(0, vaultId, null, "Sealed", "encrypted", LocalDateTime.now(CLOCK)));
        vaultUseCase.seal(vaultId, actor);

        assertThrows(ValidationException.class, () -> useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.HOURS, TODAY, "1", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.update(vaultId, pending.getId(), actor, memberOne,
                input(ContributionType.HOURS, TODAY, "3", null, null, null, null)));
        assertThrows(ValidationException.class, () -> useCase.delete(vaultId, pending.getId(), actor));
        assertThrows(ValidationException.class, () -> useCase.review(vaultId, pending.getId(), actor, memberTwo,
                ReviewDecision.APPROVE, null));
    }

    @Test
    void summarizesVerifiedContributionsAndCalculatesEquityOnlyFromVerified() {
        vaultUseCase.updateCalculatorSettings(vaultId, actor, new RiskWeights(decimal("1"), decimal("1.5"),
                decimal("2")), decimal("50"), decimal("1000"));
        Contribution hours = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "2", null, null, null, null));
        hours.changeStatus(ContributionStatus.VERIFIED);
        contributions.update(hours);
        Contribution pending = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.HOURS, TODAY, "10", null, null, null, null));
        Contribution capital = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.CAPITAL, TODAY, null, "40", null, null, null));
        capital.changeStatus(ContributionStatus.VERIFIED);
        contributions.update(capital);
        Contribution ip = useCase.record(vaultId, actor, memberOne,
                input(ContributionType.IP, TODAY, null, "20", null, null, null));
        ip.changeStatus(ContributionStatus.VERIFIED);
        contributions.update(ip);
        Contribution secondMember = useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.HOURS, TODAY, "1", null, null, null, null));
        secondMember.changeStatus(ContributionStatus.VERIFIED);
        contributions.update(secondMember);
        Contribution rejected = useCase.record(vaultId, actor, memberTwo,
                input(ContributionType.CAPITAL, TODAY, null, "500", null, null, null));
        rejected.changeStatus(ContributionStatus.REJECTED);
        contributions.update(rejected);

        var summaries = useCase.summarize(vaultId, actor, null, null, null);
        var first = summaries.stream().filter(item -> item.memberId() == memberOne).findFirst().orElseThrow();
        assertEquals(decimal("2.00"), first.verifiedHours());
        assertEquals(decimal("40.00"), first.verifiedCapital());
        assertEquals(decimal("20.00"), first.verifiedIp());
        assertEquals(decimal("120.00"), first.weightedValue());
        assertEquals(1, first.pendingCount());
        var capitalOnly = useCase.summarize(vaultId, actor, ContributionType.CAPITAL,
                ContributionStatus.VERIFIED, memberOne).getFirst();
        assertEquals(decimal("40.00"), capitalOnly.verifiedCapital());
        assertEquals(0, capitalOnly.pendingCount());

        List<EquityCalculator.Allocation> allocations = useCase.calculateEquity(vaultId, actor);
        assertEquals(3, allocations.size());
        assertEquals(decimal("85.71"), allocations.get(0).sharePercent());
        assertEquals(decimal("428.55"), allocations.get(0).royalty());
        assertEquals(decimal("14.29"), allocations.get(1).sharePercent());
        assertEquals(decimal("100.00"), allocations.stream().map(EquityCalculator.Allocation::sharePercent)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(decimal("71.45"), allocations.get(1).royalty());

        List<EquityCalculator.Allocation> preview = useCase.calculateEquity(vaultId, actor,
                new RiskWeights(decimal("1"), decimal("1.5"), decimal("2")), decimal("50"), decimal("1000"),
                java.util.Map.of(hoursRole, decimal("20")));
        assertEquals(decimal("100.00"), preview.stream().map(EquityCalculator.Allocation::sharePercent)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void summaryReportsMissingRoleAsNotFound() {
        roles.deleteById(hoursRole);
        assertThrows(EntityNotFoundException.class, () -> useCase.summarize(vaultId, actor, null, null, null));
    }

    @Test
    void summaryRejectsStoredContributionWithNoType() {
        contributions.saveNew(new Contribution(0, vaultId, memberOne, null, TODAY, null, decimal("1"),
                null, null, ContributionStatus.VERIFIED, LocalDateTime.now(CLOCK)));
        assertThrows(IllegalStateException.class, () -> useCase.summarize(vaultId, actor, null, null, null));
    }

    private static IContributionRepository repositoryProxy(IContributionRepository delegate, String failingMethod) {
        return (IContributionRepository) Proxy.newProxyInstance(IContributionRepository.class.getClassLoader(),
                new Class<?>[] {IContributionRepository.class}, (proxy, method, args) -> {
                    if (method.getName().equals(failingMethod)) {
                        throw new IllegalStateException("simulated repository failure");
                    }
                    try {
                        return method.invoke(delegate, args);
                    } catch (InvocationTargetException exception) {
                        throw exception.getCause();
                    }
                });
    }

    private static ContributionUseCase.ContributionInput input(ContributionType type, LocalDate date, String hours,
                                                                String amount, String description,
                                                                byte[] evidence, String contentType) {
        return new ContributionUseCase.ContributionInput(type, date, parse(hours), parse(amount), description,
                evidence, contentType);
    }

    private static BigDecimal parse(String value) {
        return value == null ? null : decimal(value);
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
