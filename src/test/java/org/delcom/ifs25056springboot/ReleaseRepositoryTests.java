package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.adapter.repository.SchemaInitializer;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultGuardianApproval;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.repository.IVaultRepository;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleaseRepositoryTests {
    private InMemoryVaultGuardianApprovalRepository memoryApprovals;
    private InMemoryVaultShareSnapshotRepository memorySnapshots;
    private JdbcVaultGuardianApprovalRepository jdbcApprovals;
    private JdbcVaultShareSnapshotRepository jdbcSnapshots;
    private IVaultRepository jdbcVaults;
    private JdbcUserRepository jdbcUsers;
    private JdbcVaultMemberRepository jdbcMembers;
    private int vaultId;
    private int firstMember;
    private int secondMember;
    private LocalDateTime created;

    @BeforeEach
    void setUp() {
        memoryApprovals = new InMemoryVaultGuardianApprovalRepository();
        memorySnapshots = new InMemoryVaultShareSnapshotRepository();
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        SchemaInitializer.initialize(source);
        jdbcUsers = new JdbcUserRepository(source);
        var owner = jdbcUsers.saveNew("owner", "hash", "Owner", Role.USER);
        jdbcVaults = new JdbcVaultRepository(source);
        Vault vault = jdbcVaults.saveNew(new Vault(0, owner.getId(), "Release", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, LocalDateTime.of(2026, 12, 11, 0, 0),
                new RiskWeights()));
        vaultId = vault.getId();
        JdbcMemberRoleRepository roles = new JdbcMemberRoleRepository(source);
        int roleId = roles.saveNew(new org.delcom.ifs25056springboot.domain.entity.MemberRole(
                0, vaultId, "Wali", BigDecimal.ZERO)).getId();
        jdbcMembers = new JdbcVaultMemberRepository(source);
        firstMember = jdbcMembers.saveNew(new VaultMember(0, vaultId, "Wali 1", null, roleId)).getId();
        secondMember = jdbcMembers.saveNew(new VaultMember(0, vaultId, "Wali 2", null, roleId)).getId();
        jdbcApprovals = new JdbcVaultGuardianApprovalRepository(source);
        jdbcSnapshots = new JdbcVaultShareSnapshotRepository(source);
        created = LocalDateTime.of(2026, 12, 11, 1, 2, 3);
    }

    @Test
    void inMemoryRepositoriesEnforceUniqueApprovalsAndReplaceSnapshots() {
        VaultGuardianApproval approval = new VaultGuardianApproval(vaultId, firstMember, created);
        memoryApprovals.saveNew(approval);
        assertEquals(List.of(approval), memoryApprovals.findByVaultId(vaultId));
        assertTrue(memoryApprovals.findByVaultId(vaultId + 1).isEmpty());
        assertEquals(approval, memoryApprovals.findByVaultAndMember(vaultId, firstMember).orElseThrow());
        assertTrue(memoryApprovals.findByVaultAndMember(vaultId, secondMember).isEmpty());
        assertThrows(IllegalStateException.class, () -> memoryApprovals.saveNew(approval));

        VaultShareSnapshot first = new VaultShareSnapshot(vaultId, firstMember,
                new BigDecimal("50.005"), created);
        VaultShareSnapshot second = new VaultShareSnapshot(vaultId, secondMember,
                new BigDecimal("49.995"), created);
        memorySnapshots.replaceForVault(vaultId, List.of(first, second));
        assertEquals(new BigDecimal("50.01"), memorySnapshots.findByVaultId(vaultId).getFirst().percent());
        memorySnapshots.replaceForVault(vaultId + 1,
                List.of(new VaultShareSnapshot(vaultId + 1, secondMember, BigDecimal.ZERO, created)));
        assertEquals(2, memorySnapshots.findByVaultId(vaultId).size());
        memorySnapshots.replaceForVault(vaultId, List.of(first));
        assertEquals(1, memorySnapshots.findByVaultId(vaultId).size());
        assertThrows(IllegalArgumentException.class, () -> memorySnapshots.replaceForVault(vaultId,
                List.of(new VaultShareSnapshot(vaultId + 1, firstMember, BigDecimal.ZERO, created))));
        memoryApprovals.saveNew(new VaultGuardianApproval(vaultId + 1, secondMember, created));
        memorySnapshots.deleteByVaultId(vaultId);
        memoryApprovals.deleteByVaultId(vaultId);
        assertTrue(memorySnapshots.findByVaultId(vaultId).isEmpty());
        assertTrue(memoryApprovals.findByVaultId(vaultId).isEmpty());
        assertEquals(1, memorySnapshots.findByVaultId(vaultId + 1).size());
        memorySnapshots.deleteByVaultId(vaultId + 1);
        memoryApprovals.deleteByVaultId(vaultId + 1);
        assertTrue(memoryApprovals.findByVaultId(vaultId + 1).isEmpty());
    }

    @Test
    void jdbcRepositoriesRoundTripReplaceEnforceUniqueAndCascade() {
        VaultGuardianApproval first = jdbcApprovals.saveNew(
                new VaultGuardianApproval(vaultId, firstMember, created));
        assertEquals(first, jdbcApprovals.findByVaultAndMember(vaultId, firstMember).orElseThrow());
        assertEquals(List.of(first), jdbcApprovals.findByVaultId(vaultId));
        assertTrue(jdbcApprovals.findByVaultAndMember(vaultId, secondMember).isEmpty());
        assertThrows(IllegalStateException.class, () -> jdbcApprovals.saveNew(first));

        VaultShareSnapshot firstShare = new VaultShareSnapshot(vaultId, firstMember,
                new BigDecimal("50.005"), created);
        VaultShareSnapshot secondShare = new VaultShareSnapshot(vaultId, secondMember,
                new BigDecimal("49.995"), created);
        jdbcSnapshots.replaceForVault(vaultId, List.of(firstShare, secondShare));
        assertEquals(new BigDecimal("50.01"), jdbcSnapshots.findByVaultId(vaultId).getFirst().percent());
        jdbcSnapshots.replaceForVault(vaultId, List.of(new VaultShareSnapshot(vaultId, firstMember,
                new BigDecimal("100"), created.plusMinutes(1))));
        assertEquals(1, jdbcSnapshots.findByVaultId(vaultId).size());
        assertThrows(IllegalArgumentException.class, () -> jdbcSnapshots.replaceForVault(vaultId,
                List.of(new VaultShareSnapshot(vaultId + 1, firstMember, BigDecimal.ZERO, created))));
        assertEquals(1, jdbcSnapshots.findByVaultId(vaultId).size());

        jdbcApprovals.deleteByVaultId(vaultId);
        jdbcSnapshots.deleteByVaultId(vaultId);
        assertTrue(jdbcApprovals.findByVaultId(vaultId).isEmpty());
        assertTrue(jdbcSnapshots.findByVaultId(vaultId).isEmpty());

        jdbcSnapshots.replaceForVault(vaultId, List.of(firstShare));
        jdbcApprovals.saveNew(first);
        jdbcUsers.deleteById(jdbcVaults.findById(vaultId).orElseThrow().getUserId());
        assertTrue(jdbcApprovals.findByVaultId(vaultId).isEmpty());
        assertTrue(jdbcSnapshots.findByVaultId(vaultId).isEmpty());
        assertFalse(jdbcVaults.findById(vaultId).isPresent());
    }
}
