package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VaultDomainTests {
    @Test
    void riskWeightsHaveDefaultsAndEnforceInclusiveBounds() {
        RiskWeights defaults = new RiskWeights();
        assertEquals(new BigDecimal("1.0"), defaults.getHours());
        assertEquals(new BigDecimal("1.5"), defaults.getCapital());
        assertEquals(new BigDecimal("2.0"), defaults.getIp());
        assertEquals(new BigDecimal("0.1"), new RiskWeights(new BigDecimal("0.1"),
                new BigDecimal("5.0"), new BigDecimal("1.0")).getHours());
        assertThrows(IllegalArgumentException.class, () -> new RiskWeights(null, BigDecimal.ONE, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> new RiskWeights(new BigDecimal("0.09"),
                BigDecimal.ONE, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> new RiskWeights(BigDecimal.ONE,
                new BigDecimal("5.01"), BigDecimal.ONE));
    }

    @Test
    void entitiesExposeAndUpdateTheirDomainState() {
        LocalDateTime created = LocalDateTime.of(2026, 12, 1, 10, 0);
        Vault vault = new Vault(7, 9, "Vault", "Desc", VaultStatus.DRAFT,
                new BigDecimal("12.345"), new BigDecimal("99.995"), 1, created, new RiskWeights());
        assertEquals(7, vault.getId());
        assertEquals(9, vault.getUserId());
        assertEquals("Vault", vault.getName());
        assertEquals("Desc", vault.getDescription());
        assertEquals(VaultStatus.DRAFT, vault.getStatus());
        assertEquals(new BigDecimal("12.35"), vault.getRoyaltyPoolPercent());
        assertEquals(new BigDecimal("100.00"), vault.getRoyaltyRevenue());
        assertEquals(1, vault.getRequiredApprovals());
        assertEquals(created, vault.getCreatedAt());
        assertEquals(new BigDecimal("1.0"), vault.getRiskWeights().getHours());
        vault.updateDetails("Updated", null);
        vault.changeStatus(VaultStatus.RELEASED);
        vault.setRequiredApprovals(3);
        vault.updateCalculatorSettings(new RiskWeights(), null, null);
        assertEquals("Updated", vault.getName());
        assertEquals(null, vault.getDescription());
        assertEquals(VaultStatus.RELEASED, vault.getStatus());
        assertEquals(3, vault.getRequiredApprovals());
        assertEquals(new BigDecimal("0.00"), vault.getRoyaltyPoolPercent());
        assertEquals(new BigDecimal("0.00"), vault.getRoyaltyRevenue());

        MemberRole role = new MemberRole(1, 7, "Role", new BigDecimal("1.005"));
        assertEquals(1, role.getId());
        assertEquals(7, role.getVaultId());
        assertEquals("Role", role.getName());
        assertEquals(new BigDecimal("1.01"), role.getHourlyRate());
        role.update("Updated role", new BigDecimal("2.005"));
        assertEquals("Updated role", role.getName());
        assertEquals(new BigDecimal("2.01"), role.getHourlyRate());
        assertEquals(new BigDecimal("0.00"), new MemberRole(2, 7, "Free", null).getHourlyRate());

        VaultMember member = new VaultMember(2, 7, "Name", null, 1);
        assertEquals(2, member.getId());
        assertEquals(7, member.getVaultId());
        assertEquals("Name", member.getName());
        assertEquals(null, member.getEmail());
        assertEquals(1, member.getRoleId());
        assertEquals(VaultMemberStatus.ACTIVE, member.getStatus());
        member.update("New Name", "email@example.test", 3);
        member.markLeft();
        assertEquals("New Name", member.getName());
        assertEquals("email@example.test", member.getEmail());
        assertEquals(3, member.getRoleId());
        assertEquals(VaultMemberStatus.LEFT, member.getStatus());
    }

    @Test
    void vaultLifecycleRejectsInvalidStateTransitions() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 1, 10, 0);
        Vault vault = new Vault(1, 1, "Vault", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, now, new RiskWeights());
        assertThrows(IllegalStateException.class, () -> vault.checkIn(now));
        assertThrows(IllegalStateException.class, () -> vault.release(now));
        assertThrows(IllegalStateException.class, vault::cancel);
        vault.seal(now);
        assertThrows(IllegalStateException.class, () -> vault.seal(now));
        vault.checkIn(now.plusDays(1));
        assertEquals(now.plusDays(1), vault.getLastCheckIn());
        vault.release(now.plusDays(2));
        assertEquals(now.plusDays(2), vault.getReleasedAt());
        assertThrows(IllegalStateException.class, () -> vault.release(now));

        Vault cancelled = new Vault(2, 1, "Vault 2", null, VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, now, new RiskWeights());
        assertThrows(IllegalStateException.class, cancelled::cancel);
        cancelled.seal(now);
        cancelled.cancel();
        assertEquals(VaultStatus.CANCELLED, cancelled.getStatus());
        assertThrows(IllegalStateException.class, () -> cancelled.checkIn(now));
    }
}
