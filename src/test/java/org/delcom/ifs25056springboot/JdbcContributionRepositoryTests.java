package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.JdbcContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcContributionReviewRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultRepository;
import org.delcom.ifs25056springboot.adapter.repository.SchemaInitializer;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcContributionRepositoryTests {
    private JdbcContributionRepository contributions;
    private JdbcContributionReviewRepository reviews;
    private JdbcVaultRepository vaults;
    private JdbcUserRepository users;
    private DataSource dataSource;
    private int vaultId;
    private int memberId;
    private int reviewerId;

    @BeforeEach
    void setUp() {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        dataSource = source;
        SchemaInitializer.initialize(dataSource);
        SchemaInitializer.initialize(dataSource);
        users = new JdbcUserRepository(dataSource);
        var owner = users.saveNew("owner", "hash", "Owner", Role.USER);
        var reviewerUser = users.saveNew("reviewer", "hash", "Reviewer", Role.USER);
        vaults = new JdbcVaultRepository(dataSource);
        Vault vault = vaults.saveNew(new Vault(0, owner.getId(), "Vault", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, LocalDateTime.of(2026, 12, 1, 10, 0),
                new org.delcom.ifs25056springboot.domain.entity.RiskWeights()));
        vaultId = vault.getId();
        JdbcMemberRoleRepository roleRepository = new JdbcMemberRoleRepository(dataSource);
        MemberRole role = roleRepository.saveNew(new MemberRole(0, vaultId, "Role", new BigDecimal("100")));
        JdbcVaultMemberRepository memberRepository = new JdbcVaultMemberRepository(dataSource);
        memberId = memberRepository.saveNew(new VaultMember(0, vaultId, "Member", null, role.getId())).getId();
        reviewerId = memberRepository.saveNew(new VaultMember(0, vaultId, "Reviewer member", null, role.getId())).getId();
        contributions = new JdbcContributionRepository(dataSource);
        reviews = new JdbcContributionReviewRepository(dataSource);
    }

    @Test
    void jdbcContributionAndReviewRepositoriesRoundTripAndCascade() {
        LocalDateTime created = LocalDateTime.of(2026, 12, 2, 9, 15);
        Contribution contribution = contributions.saveNew(new Contribution(0, vaultId, memberId,
                ContributionType.CAPITAL, LocalDate.of(2026, 12, 1), null, new BigDecimal("25.005"),
                "Investment", "proof.png", ContributionStatus.PENDING, created));
        assertEquals(new BigDecimal("25.01"), contribution.getAmount());
        assertEquals(1, contributions.findAll().size());
        assertEquals(1, contributions.findByVaultId(vaultId).size());
        assertEquals(1, contributions.findBy(c -> c.getType() == ContributionType.CAPITAL).size());
        assertTrue(contributions.findById(-1).isEmpty());
        assertEquals(created, contributions.findById(contribution.getId()).orElseThrow().getCreatedAt());

        contribution.update(ContributionType.HOURS, LocalDate.of(2026, 12, 2), new BigDecimal("2.50"),
                null, "Hours", null);
        contribution.changeStatus(ContributionStatus.VERIFIED);
        contributions.update(contribution);
        Contribution updated = contributions.findById(contribution.getId()).orElseThrow();
        assertEquals(ContributionType.HOURS, updated.getType());
        assertEquals(new BigDecimal("2.50"), updated.getHours());
        assertEquals(ContributionStatus.VERIFIED, updated.getStatus());

        ContributionReview review = reviews.saveNew(new ContributionReview(0, contribution.getId(), reviewerId,
                ReviewDecision.APPROVE, "checked", created));
        assertEquals(1, reviews.findAll().size());
        assertEquals(1, reviews.findByContributionId(contribution.getId()).size());
        assertEquals(1, reviews.findBy(r -> r.getDecision() == ReviewDecision.APPROVE).size());
        assertEquals(review.getId(), reviews.findByContributionAndReviewer(contribution.getId(), reviewerId)
                .orElseThrow().getId());
        assertTrue(reviews.findByContributionAndReviewer(contribution.getId(), 999).isEmpty());
        assertTrue(reviews.findById(-1).isEmpty());
        assertThrows(IllegalStateException.class, () -> reviews.saveNew(new ContributionReview(0,
                contribution.getId(), reviewerId, ReviewDecision.REJECT, null, created)));
        assertThrows(UnsupportedOperationException.class, () -> reviews.update(review));
        assertTrue(reviews.deleteById(review.getId()));
        assertFalse(reviews.deleteById(review.getId()));

        reviews.saveNew(new ContributionReview(0, contribution.getId(), reviewerId,
                ReviewDecision.REJECT, "bulk delete", created));
        reviews.deleteByContributionId(contribution.getId());
        assertTrue(reviews.findByContributionId(contribution.getId()).isEmpty());
        ContributionReview cascadeReview = reviews.save(new ContributionReview(0, contribution.getId(),
                reviewerId, ReviewDecision.APPROVE, null, created));
        assertTrue(contributions.deleteById(contribution.getId()));
        assertTrue(reviews.findByContributionId(contribution.getId()).isEmpty());
        assertFalse(contributions.deleteById(contribution.getId()));
        assertFalse(reviews.deleteById(cascadeReview.getId()));
    }

    @Test
    void deletingMemberCascadesTheirContributionsAndReviews() {
        Contribution contribution = contributions.save(new Contribution(0, vaultId, memberId,
                ContributionType.IP, LocalDate.of(2026, 12, 1), null, new BigDecimal("50"),
                null, null, ContributionStatus.PENDING, LocalDateTime.now()));
        reviews.saveNew(new ContributionReview(0, contribution.getId(), reviewerId, ReviewDecision.REJECT,
                null, LocalDateTime.now()));
        new JdbcVaultMemberRepository(dataSource).deleteById(memberId);
        assertTrue(contributions.findByVaultId(vaultId).isEmpty());
        assertTrue(reviews.findAll().isEmpty());
    }

    @Test
    void mapsNullableDateDefensively() throws Exception {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement alter = connection.prepareStatement(
                     "ALTER TABLE contributions ALTER COLUMN contribution_date DROP NOT NULL")) {
            alter.executeUpdate();
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement insert = connection.prepareStatement("""
                     INSERT INTO contributions (vault_id, member_id, type, contribution_date, hours, amount,
                     description, evidence_path, status, created_at)
                     VALUES (?, ?, 'HOURS', NULL, 1, NULL, NULL, NULL, 'PENDING', ?)
                     """)) {
            insert.setInt(1, vaultId);
            insert.setInt(2, memberId);
            insert.setTimestamp(3, java.sql.Timestamp.valueOf(LocalDateTime.now()));
            insert.executeUpdate();
        }
        assertNull(contributions.findByVaultId(vaultId).getFirst().getDate());
    }
}
