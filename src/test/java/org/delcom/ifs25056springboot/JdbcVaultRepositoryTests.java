package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.JdbcMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultRepository;
import org.delcom.ifs25056springboot.adapter.repository.SchemaInitializer;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcVaultRepositoryTests {
    private JdbcVaultRepository vaults;
    private JdbcMemberRoleRepository roles;
    private JdbcVaultMemberRepository members;
    private JdbcUserRepository users;
    private DataSource dataSource;
    private int ownerId;

    @BeforeEach
    void setUp() {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        dataSource = source;
        SchemaInitializer.initialize(dataSource);
        SchemaInitializer.initialize(dataSource);
        users = new JdbcUserRepository(dataSource);
        ownerId = users.saveNew("user", "hash", "User", Role.USER).getId();
        vaults = new JdbcVaultRepository(dataSource);
        roles = new JdbcMemberRoleRepository(dataSource);
        members = new JdbcVaultMemberRepository(dataSource);
    }

    @Test
    void jdbcRepositoriesCrudRoundTripAndCascade() {
        Vault vault = vaults.saveNew(new Vault(0, ownerId, "Vault", "Description", VaultStatus.DRAFT,
                new BigDecimal("25.50"), new BigDecimal("1000.005"), 1,
                java.time.LocalDateTime.now().withNano(0),
                new org.delcom.ifs25056springboot.domain.entity.RiskWeights()));
        assertEquals(1, vaults.findAll().size());
        assertEquals(1, vaults.findByUserId(ownerId).size());
        assertEquals(1, vaults.findBy(v -> v.getName().equals("Vault")).size());
        assertTrue(vaults.findById(-1).isEmpty());
        assertEquals(new BigDecimal("1000.01"), vault.getRoyaltyRevenue());

        vault.updateDetails("Updated", null);
        vault.changeStatus(VaultStatus.SEALED);
        LocalDateTime lastCheckIn = java.time.LocalDateTime.of(2026, 12, 1, 12, 30);
        vault.setReleaseCondition(ReleaseCondition.inactivity(30));
        vault.checkIn(lastCheckIn);
        vault.setRequiredApprovals(2);
        BigDecimal preciseHoursWeight = new BigDecimal("1.123456789");
        vault.updateCalculatorSettings(new org.delcom.ifs25056springboot.domain.entity.RiskWeights(
                preciseHoursWeight, new BigDecimal("1.2"), new BigDecimal("1.3")),
                new BigDecimal("33.33"), new BigDecimal("500"));
        vaults.update(vault);
        assertEquals(VaultStatus.SEALED, vaults.findById(vault.getId()).orElseThrow().getStatus());
        assertEquals(2, vaults.findById(vault.getId()).orElseThrow().getRequiredApprovals());
        assertEquals(0, vaults.findById(vault.getId()).orElseThrow().getRiskWeights().getHours()
                .compareTo(preciseHoursWeight));
        assertEquals(ReleaseCondition.inactivity(30),
                vaults.findById(vault.getId()).orElseThrow().getReleaseCondition());
        assertEquals(lastCheckIn, vaults.findById(vault.getId()).orElseThrow().getLastCheckIn());

        MemberRole role = roles.saveNew(new MemberRole(0, vault.getId(), "Developer", new BigDecimal("125.555")));
        assertEquals(new BigDecimal("125.56"), role.getHourlyRate());
        assertEquals(1, roles.findAll().size());
        assertEquals(1, roles.findByVaultId(vault.getId()).size());
        assertEquals(1, roles.findBy(r -> r.getName().equals("Developer")).size());
        assertTrue(roles.findById(-1).isEmpty());
        role.update("Engineer", new BigDecimal("200"));
        roles.update(role);
        assertEquals("Engineer", roles.findById(role.getId()).orElseThrow().getName());

        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE vault_members DROP COLUMN status");
        } catch (java.sql.SQLException exception) {
            throw new AssertionError(exception);
        }
        SchemaInitializer.initialize(dataSource);
        VaultMember member = members.saveNew(new VaultMember(0, vault.getId(), "Ayu", null, role.getId()));
        assertEquals(1, members.findAll().size());
        assertEquals(1, members.findByVaultId(vault.getId()).size());
        assertEquals(1, members.findByRoleId(role.getId()).size());
        assertEquals(1, members.findBy(m -> m.getName().equals("Ayu")).size());
        assertTrue(members.findById(-1).isEmpty());
        member.update("Ayu Baru", "ayu@example.test", role.getId());
        members.update(member);
        assertEquals("Ayu Baru", members.findById(member.getId()).orElseThrow().getName());
        assertEquals(VaultMemberStatus.ACTIVE, members.findById(member.getId()).orElseThrow().getStatus());
        assertTrue(members.markLeft(member.getId()));
        assertEquals(VaultMemberStatus.LEFT, members.findById(member.getId()).orElseThrow().getStatus());
        assertFalse(members.markLeft(member.getId()));
        assertFalse(members.markLeft(999));
        members.deleteByRoleId(role.getId());
        assertTrue(members.findAll().isEmpty());
        assertTrue(roles.deleteById(role.getId()));
        assertFalse(roles.deleteById(role.getId()));

        MemberRole cascadeRole = roles.saveNew(new MemberRole(0, vault.getId(), "Other", BigDecimal.ZERO));
        members.saveNew(new VaultMember(0, vault.getId(), "Member", null, cascadeRole.getId()));
        VaultMember deleteOne = members.save(new VaultMember(0, vault.getId(), "Delete one", null, cascadeRole.getId()));
        assertTrue(members.deleteById(deleteOne.getId()));
        assertFalse(members.deleteById(deleteOne.getId()));
        members.saveNew(new VaultMember(0, vault.getId(), "Bulk delete", null, cascadeRole.getId()));
        members.deleteByVaultId(vault.getId());
        assertTrue(members.findByVaultId(vault.getId()).isEmpty());
        LocalDateTime releasedAt = lastCheckIn.plusDays(2);
        vault.release(releasedAt);
        vaults.update(vault);
        assertEquals(releasedAt, vaults.findById(vault.getId()).orElseThrow().getReleasedAt());
        Vault additional = vaults.save(new Vault(0, ownerId, "Additional", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, java.time.LocalDateTime.now(),
                new org.delcom.ifs25056springboot.domain.entity.RiskWeights()));
        roles.save(new MemberRole(0, additional.getId(), "Saved alias", BigDecimal.ZERO));
        assertTrue(vaults.deleteById(vault.getId()));
        assertEquals(1, roles.findAll().size());
        assertTrue(vaults.deleteById(additional.getId()));
        assertTrue(roles.findAll().isEmpty());
        assertTrue(members.findAll().isEmpty());
        assertFalse(vaults.deleteById(vault.getId()));
    }

    @Test
    void deletingOwnerCascadesVaultRecords() {
        Vault vault = vaults.saveNew(new Vault(0, ownerId, "Vault", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, java.time.LocalDateTime.now(),
                new org.delcom.ifs25056springboot.domain.entity.RiskWeights()));
        users.deleteById(ownerId);
        assertTrue(vaults.findById(vault.getId()).isEmpty());
    }

    @Test
    void jdbcVaultMessageRepositoryRoundTripsEncryptedContentAndCascades() {
        Vault vault = vaults.saveNew(new Vault(0, ownerId, "Message vault", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, java.time.LocalDateTime.now(),
                new org.delcom.ifs25056springboot.domain.entity.RiskWeights()));
        MemberRole role = roles.saveNew(new MemberRole(0, vault.getId(), "Role", BigDecimal.ZERO));
        VaultMember recipient = members.saveNew(new VaultMember(0, vault.getId(), "Recipient", null, role.getId()));
        JdbcVaultMessageRepository messages = new JdbcVaultMessageRepository(dataSource);
        java.time.LocalDateTime created = java.time.LocalDateTime.of(2026, 12, 11, 9, 15);
        VaultMessage message = messages.saveNew(new VaultMessage(0, vault.getId(), recipient.getId(),
                "Title", "iv+ciphertext", created));
        messages.save(new VaultMessage(0, vault.getId(), null, "Broadcast", "encrypted", created.plusMinutes(1)));

        assertEquals(2, messages.findAll().size());
        assertEquals(2, messages.findByVaultId(vault.getId()).size());
        assertEquals(1, messages.findBy(item -> item.getRecipientMemberId() == null).size());
        assertEquals(created, messages.findById(message.getId()).orElseThrow().getCreatedAt());
        assertEquals("iv+ciphertext", messages.findById(message.getId()).orElseThrow().getEncryptedBody());
        assertTrue(messages.findById(-1).isEmpty());
        message.update(null, "Updated", "new-ciphertext");
        messages.update(message);
        assertEquals("Updated", messages.findById(message.getId()).orElseThrow().getTitle());
        assertTrue(messages.deleteById(message.getId()));
        assertFalse(messages.deleteById(message.getId()));

        users.deleteById(ownerId);
        assertTrue(messages.findAll().isEmpty());
    }
}
