package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultRepository;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryVaultRepositoryTests {
    private InMemoryVaultRepository vaults;
    private InMemoryMemberRoleRepository roles;
    private InMemoryVaultMemberRepository members;
    private int userId;

    @BeforeEach
    void setUp() {
        var users = new InMemoryUserRepository();
        userId = users.saveNew("user", "hash", "User", Role.USER).getId();
        vaults = new InMemoryVaultRepository();
        roles = new InMemoryMemberRoleRepository();
        members = new InMemoryVaultMemberRepository();
    }

    @Test
    void inMemoryRepositoriesSupportCrudAndFiltering() {
        Vault savedVault = vaults.saveNew(userId, "Vault", "Desc");
        Vault vault = vaults.findById(savedVault.getId()).orElseThrow();
        assertEquals(1, vaults.findAll().size());
        assertEquals(1, vaults.findByUserId(userId).size());
        assertEquals(1, vaults.findBy(v -> v.getName().equals("Vault")).size());
        assertTrue(vaults.findById(-1).isEmpty());
        vault.updateDetails("Updated", null);
        vault.changeStatus(VaultStatus.SEALED);
        vault.setRequiredApprovals(2);
        vault.updateCalculatorSettings(vault.getRiskWeights(), new BigDecimal("10.505"), new BigDecimal("9"));
        vaults.update(vault);
        assertEquals(VaultStatus.SEALED, vaults.findById(vault.getId()).orElseThrow().getStatus());
        assertEquals(new BigDecimal("10.51"), vaults.findById(vault.getId()).orElseThrow().getRoyaltyPoolPercent());

        MemberRole role = roles.saveNew(new MemberRole(0, vault.getId(), "Role", new BigDecimal("22")));
        assertEquals(1, roles.findByVaultId(vault.getId()).size());
        assertEquals(1, roles.findBy(r -> r.getName().equals("Role")).size());
        assertTrue(roles.findByVaultId(-1).isEmpty());
        assertTrue(roles.findById(-1).isEmpty());
        role.update("Updated role", new BigDecimal("30"));
        roles.update(role);
        assertEquals("Updated role", roles.findById(role.getId()).orElseThrow().getName());

        VaultMember member = members.saveNew(new VaultMember(0, vault.getId(), "Member", null, role.getId()));
        assertEquals(1, members.findByVaultId(vault.getId()).size());
        assertEquals(1, members.findByRoleId(role.getId()).size());
        assertEquals(1, members.findBy(m -> m.getName().equals("Member")).size());
        assertTrue(members.findByVaultId(-1).isEmpty());
        assertTrue(members.findByRoleId(-1).isEmpty());
        assertTrue(members.findById(-1).isEmpty());
        member.update("Updated member", "x@example.test", role.getId());
        members.update(member);
        assertEquals("Updated member", members.findById(member.getId()).orElseThrow().getName());
        assertTrue(members.markLeft(member.getId()));
        assertEquals(VaultMemberStatus.LEFT, members.findById(member.getId()).orElseThrow().getStatus());
        assertFalse(members.markLeft(member.getId()));
        assertFalse(members.markLeft(999));

        members.deleteByRoleId(role.getId());
        assertTrue(members.findByVaultId(vault.getId()).isEmpty());
        assertTrue(roles.deleteById(role.getId()));
        assertFalse(roles.deleteById(role.getId()));
        assertTrue(vaults.deleteById(vault.getId()));
        assertFalse(vaults.deleteById(vault.getId()));
    }

    @Test
    void supportsEntitySaveAndVaultMemberBulkDelete() {
        Vault saved = vaults.save(new Vault(50, userId, "Direct", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, LocalDateTime.now(),
                new org.delcom.ifs25056springboot.domain.entity.RiskWeights()));
        MemberRole role = roles.save(new MemberRole(51, saved.getId(), "Role", BigDecimal.ZERO));
        members.save(new VaultMember(52, saved.getId(), "Person", null, role.getId()));
        members.deleteByVaultId(saved.getId());
        assertTrue(members.findAll().isEmpty());
    }
}
