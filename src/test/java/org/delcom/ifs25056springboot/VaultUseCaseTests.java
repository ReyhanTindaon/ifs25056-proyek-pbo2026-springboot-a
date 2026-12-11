package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultRepository;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VaultUseCaseTests {
    private InMemoryUserRepository users;
    private InMemoryVaultRepository vaults;
    private InMemoryMemberRoleRepository roles;
    private InMemoryVaultMemberRepository members;
    private InMemoryVaultMessageRepository messages;
    private VaultUseCase useCase;
    private User owner;
    private User other;
    private User admin;

    @BeforeEach
    void setUp() {
        users = new InMemoryUserRepository();
        owner = users.saveNew("owner", "hash", "Owner", Role.USER);
        other = users.saveNew("other", "hash", "Other", Role.USER);
        admin = users.saveNew("admin", "hash", "Admin", Role.ADMIN);
        vaults = new InMemoryVaultRepository();
        roles = new InMemoryMemberRoleRepository();
        members = new InMemoryVaultMemberRepository();
        messages = new InMemoryVaultMessageRepository();
        useCase = new VaultUseCase(vaults, roles, members, messages, users);
    }

    @Test
    void managesVaultOwnershipStatusSettingsAndCascadingDelete() {
        Vault vault = useCase.createVault(owner, "  Tim A  ", " deskripsi ");
        assertEquals("Tim A", vault.getName());
        assertEquals(VaultStatus.DRAFT, vault.getStatus());
        assertEquals(1, vault.getRequiredApprovals());
        assertEquals(new RiskWeights().getHours(), vault.getRiskWeights().getHours());
        assertEquals(1, useCase.listVaults(owner).size());
        assertEquals(0, useCase.listVaults(other).size());
        assertEquals(1, useCase.listVaults(admin).size());
        assertEquals(vault, useCase.getVault(vault.getId(), admin));
        assertTrue(useCase.listRoles(vault.getId(), owner).isEmpty());
        int vaultId = vault.getId();
        assertThrows(EntityNotFoundException.class, () -> useCase.getVault(vaultId, other));

        vault = useCase.updateVault(vault.getId(), owner, "Baru", "catatan", VaultStatus.DRAFT, 3);
        assertEquals(3, vault.getRequiredApprovals());
        MemberRole role = useCase.createRole(vault.getId(), owner, "Editor", decimal("100"));
        var member = useCase.createMember(vault.getId(), owner, "Nina", null, role.getId());
        vault.setReleaseCondition(ReleaseCondition.date(java.time.LocalDateTime.now().plusDays(2)));
        vaults.update(vault);
        messages.saveNew(new VaultMessage(0, vault.getId(), null, "Pesan", "encrypted",
                java.time.LocalDateTime.now()));
        vault = useCase.seal(vault.getId(), owner);
        assertEquals(VaultStatus.SEALED, vault.getStatus());
        int sealedVaultId = vault.getId();
        assertThrows(ValidationException.class, () -> useCase.updateCalculatorSettings(sealedVaultId, owner,
                new RiskWeights(), decimal("0"), decimal("0")));
        assertThrows(ValidationException.class,
                () -> useCase.createRole(sealedVaultId, owner, "Blocked", decimal("10")));
        assertThrows(ValidationException.class,
                () -> useCase.createMember(sealedVaultId, owner, "Blocked", null, role.getId()));
        assertThrows(ValidationException.class, () -> useCase.updateVault(sealedVaultId, owner, "x", null,
                VaultStatus.DRAFT, 1));
        Vault secondVault = useCase.createVault(owner, "Other", null);
        assertThrows(EntityNotFoundException.class, () -> useCase.getRole(secondVault.getId(), role.getId(), owner));
        assertThrows(EntityNotFoundException.class,
                () -> useCase.getMember(secondVault.getId(), member.getId(), owner));
        assertEquals(1, useCase.listMembers(vault.getId(), owner).size());
        useCase.deleteVault(vault.getId(), owner);
        useCase.deleteVault(secondVault.getId(), owner);
        assertTrue(vaults.findAll().isEmpty());
        assertTrue(roles.findAll().isEmpty());
        assertTrue(members.findAll().isEmpty());
    }

    @Test
    void sealingRequiresAtLeastOneMemberAndOneMessage() {
        Vault noMembers = useCase.createVault(owner, "No members", null);
        noMembers.setReleaseCondition(ReleaseCondition.date(java.time.LocalDateTime.now().plusDays(1)));
        vaults.update(noMembers);
        messages.saveNew(new VaultMessage(0, noMembers.getId(), null, "title", "encrypted",
                java.time.LocalDateTime.now()));
        assertThrows(ValidationException.class, () -> useCase.seal(noMembers.getId(), owner));

        Vault noMessages = useCase.createVault(owner, "No messages", null);
        noMessages.setReleaseCondition(ReleaseCondition.date(java.time.LocalDateTime.now().plusDays(1)));
        vaults.update(noMessages);
        MemberRole role = useCase.createRole(noMessages.getId(), owner, "Role", decimal("1"));
        useCase.createMember(noMessages.getId(), owner, "Member", null, role.getId());
        assertThrows(ValidationException.class, () -> useCase.seal(noMessages.getId(), owner));
        assertThrows(EntityNotFoundException.class, () -> useCase.seal(noMessages.getId(), other));
    }

    @Test
    void sealingValidatesEveryReleaseConditionTypeAndBoundary() {
        ReleaseCondition[] invalidConditions = {
                null,
                new ReleaseCondition(null, null, null, null),
                ReleaseCondition.date(null),
                ReleaseCondition.inactivity(0),
                ReleaseCondition.inactivity(366),
                new ReleaseCondition(ReleaseCondition.Type.INACTIVITY, null, null, null),
                ReleaseCondition.guardianApproval(0),
                ReleaseCondition.guardianApproval(2),
                new ReleaseCondition(ReleaseCondition.Type.GUARDIAN_APPROVAL, null, null, null)
        };
        for (ReleaseCondition condition : invalidConditions) {
            Vault vault = vaultReadyToSeal("Invalid");
            vault.setReleaseCondition(condition);
            vaults.update(vault);
            assertThrows(ValidationException.class, () -> useCase.seal(vault.getId(), owner));
        }

        assertSealSucceedsWith(ReleaseCondition.date(LocalDateTime.now().plusDays(1)), "Wali");
        assertSealSucceedsWith(ReleaseCondition.inactivity(1), "Wali");
        assertSealSucceedsWith(ReleaseCondition.guardianApproval(1), "Wali");
    }

    @Test
    void sealingGuardianConditionIgnoresLeftMembersAndMissingRoles() {
        Vault leftMemberVault = vaultReadyToSeal("Left guardian");
        int leftMember = members.findByVaultId(leftMemberVault.getId()).getFirst().getId();
        useCase.markMemberLeft(leftMemberVault.getId(), leftMember, owner);
        leftMemberVault.setReleaseCondition(ReleaseCondition.guardianApproval(1));
        vaults.update(leftMemberVault);
        assertThrows(ValidationException.class, () -> useCase.seal(leftMemberVault.getId(), owner));

        Vault missingRoleVault = useCase.createVault(owner, "Missing role", null);
        MemberRole role = useCase.createRole(missingRoleVault.getId(), owner, "Wali", decimal("0"));
        useCase.createMember(missingRoleVault.getId(), owner, "Wali", null, role.getId());
        messages.saveNew(new VaultMessage(0, missingRoleVault.getId(), null, "Pesan", "encrypted",
                LocalDateTime.now()));
        roles.deleteById(role.getId());
        missingRoleVault.setReleaseCondition(ReleaseCondition.guardianApproval(1));
        vaults.update(missingRoleVault);
        assertThrows(ValidationException.class, () -> useCase.seal(missingRoleVault.getId(), owner));
    }

    private Vault vaultReadyToSeal(String name) {
        Vault vault = useCase.createVault(owner, name, null);
        MemberRole role = useCase.createRole(vault.getId(), owner, "Wali", decimal("0"));
        useCase.createMember(vault.getId(), owner, "Member", null, role.getId());
        messages.saveNew(new VaultMessage(0, vault.getId(), null, "Pesan", "encrypted",
                LocalDateTime.now()));
        return vault;
    }

    private void assertSealSucceedsWith(ReleaseCondition condition, String roleName) {
        Vault vault = useCase.createVault(owner, "Valid condition", null);
        MemberRole role = useCase.createRole(vault.getId(), owner, roleName, decimal("0"));
        useCase.createMember(vault.getId(), owner, "Member", null, role.getId());
        messages.saveNew(new VaultMessage(0, vault.getId(), null, "Pesan", "encrypted",
                LocalDateTime.now()));
        vault.setReleaseCondition(condition);
        vaults.update(vault);
        assertEquals(VaultStatus.SEALED, useCase.seal(vault.getId(), owner).getStatus());
    }

    @Test
    void createsAndUpdatesSettingsAndRoleMemberRecords() {
        Vault vault = useCase.createVault(owner, "Project", null);
        MemberRole role = useCase.createRole(vault.getId(), owner, "Dev", decimal("100.005"));
        assertEquals(decimal("100.01"), role.getHourlyRate());
        role = useCase.updateRole(vault.getId(), role.getId(), owner, "Engineer", decimal("200"));
        assertEquals("Engineer", role.getName());
        var member = useCase.createMember(vault.getId(), owner, "Ayu", "ayu@example.test", role.getId());
        int memberId = member.getId();
        member = useCase.updateMember(vault.getId(), memberId, owner, "Ayu Baru", "", role.getId());
        assertEquals("Ayu Baru", member.getName());
        assertEquals(null, member.getEmail());
        assertEquals(member.getId(), useCase.getMember(vault.getId(), member.getId(), owner).getId());
        assertEquals(role.getId(), useCase.getRole(vault.getId(), role.getId(), owner).getId());

        vault = useCase.updateCalculatorSettings(vault.getId(), owner,
                new RiskWeights(decimal("1.1"), decimal("1.2"), decimal("1.3")), decimal("25.55"), decimal("100.005"));
        assertEquals(decimal("25.55"), vault.getRoyaltyPoolPercent());
        assertEquals(decimal("100.01"), vault.getRoyaltyRevenue());
        useCase.deleteMember(vault.getId(), member.getId(), owner);
        assertFalse(members.findByVaultId(vault.getId()).stream().anyMatch(value -> value.getId() == memberId));
        useCase.deleteRole(vault.getId(), role.getId(), owner);
        assertTrue(roles.findByVaultId(vault.getId()).isEmpty());
    }

    @Test
    void roleDeletionCascadesMembers() {
        Vault vault = useCase.createVault(owner, "Project", null);
        MemberRole role = useCase.createRole(vault.getId(), owner, "Dev", decimal("10"));
        useCase.createMember(vault.getId(), owner, "Ayu", null, role.getId());
        useCase.deleteRole(vault.getId(), role.getId(), owner);
        assertTrue(members.findByVaultId(vault.getId()).isEmpty());
    }

    @Test
    void appliesExitAsAnActiveToLeftTransition() {
        Vault vault = useCase.createVault(owner, "Project", null);
        MemberRole role = useCase.createRole(vault.getId(), owner, "Role", decimal("10"));
        var member = useCase.createMember(vault.getId(), owner, "Leaver", null, role.getId());

        assertEquals(VaultMemberStatus.LEFT,
                useCase.markMemberLeft(vault.getId(), member.getId(), owner).getStatus());
        assertEquals(VaultMemberStatus.LEFT,
                useCase.getMember(vault.getId(), member.getId(), owner).getStatus());
        assertThrows(ValidationException.class, () -> useCase.markMemberLeft(vault.getId(), member.getId(), owner));
        assertThrows(EntityNotFoundException.class, () -> useCase.markMemberLeft(vault.getId(), 999, owner));
        assertThrows(EntityNotFoundException.class,
                () -> useCase.markMemberLeft(vault.getId(), member.getId(), other));
    }

    @Test
    void reportsWhenMemberExitTransitionLosesRace() {
        InMemoryVaultMemberRepository failedTransition = new InMemoryVaultMemberRepository() {
            @Override
            public boolean markLeft(int memberId) {
                return false;
            }
        };
        VaultUseCase raceUseCase = new VaultUseCase(vaults, roles, failedTransition, messages, users);
        Vault vault = raceUseCase.createVault(owner, "Project", null);
        MemberRole role = raceUseCase.createRole(vault.getId(), owner, "Role", decimal("10"));
        var member = raceUseCase.createMember(vault.getId(), owner, "Leaver", null, role.getId());

        assertThrows(ValidationException.class,
                () -> raceUseCase.markMemberLeft(vault.getId(), member.getId(), owner));
        assertEquals(VaultMemberStatus.ACTIVE, failedTransition.findById(member.getId()).orElseThrow().getStatus());
    }

    @Test
    void rejectsInvalidActorsAndVaultOperations() {
        assertThrows(ValidationException.class, () -> useCase.listVaults(null));
        assertThrows(ValidationException.class, () -> useCase.listVaults(new User(99, "n", "h", "N", Role.USER, null)));
        assertThrows(ValidationException.class, () -> useCase.createVault(owner, " ", null));
        assertThrows(ValidationException.class, () -> useCase.createVault(owner, null, null));
        assertThrows(EntityNotFoundException.class, () -> useCase.getVault(999, owner));
        Vault vault = useCase.createVault(owner, "Project", null);
        int vaultId = vault.getId();
        assertThrows(ValidationException.class, () -> useCase.updateVault(vaultId, owner, "x", null, null, 1));
        assertThrows(ValidationException.class,
                () -> useCase.updateVault(vaultId, owner, "x", null, VaultStatus.DRAFT, 0));
        assertThrows(ValidationException.class,
                () -> useCase.updateVault(vaultId, owner, "x", null, VaultStatus.SEALED, 1));
        assertThrows(ValidationException.class,
                () -> useCase.updateVault(vaultId, owner, "x", null, VaultStatus.RELEASED, 1));
        assertThrows(ValidationException.class,
                () -> useCase.updateVault(vaultId, owner, "Project", null, VaultStatus.CANCELLED, 1));
        assertThrows(EntityNotFoundException.class, () -> useCase.deleteVault(vaultId, other));
        assertThrows(EntityNotFoundException.class, () -> useCase.updateVault(999, owner, "x", null, VaultStatus.DRAFT, 1));
    }

    @Test
    void rejectsInvalidCalculatorRoleAndMemberInput() {
        Vault vault = useCase.createVault(owner, "Project", null);
        assertThrows(ValidationException.class, () -> useCase.updateCalculatorSettings(vault.getId(), owner,
                null, decimal("0"), decimal("0")));
        assertThrows(ValidationException.class, () -> useCase.updateCalculatorSettings(vault.getId(), owner,
                new RiskWeights(), null, decimal("0")));
        assertThrows(ValidationException.class, () -> useCase.updateCalculatorSettings(vault.getId(), owner,
                new RiskWeights(), decimal("-1"), decimal("0")));
        assertThrows(ValidationException.class, () -> useCase.updateCalculatorSettings(vault.getId(), owner,
                new RiskWeights(), decimal("101"), decimal("0")));
        assertThrows(ValidationException.class, () -> useCase.updateCalculatorSettings(vault.getId(), owner,
                new RiskWeights(), decimal("1"), null));
        assertThrows(ValidationException.class, () -> useCase.updateCalculatorSettings(vault.getId(), owner,
                new RiskWeights(), decimal("1"), decimal("-1")));
        assertThrows(ValidationException.class, () -> useCase.createRole(vault.getId(), owner, "", decimal("1")));
        assertThrows(ValidationException.class, () -> useCase.createRole(vault.getId(), owner, "Role", null));
        assertThrows(ValidationException.class, () -> useCase.createRole(vault.getId(), owner, "Role", decimal("-1")));
        assertThrows(EntityNotFoundException.class, () -> useCase.updateRole(vault.getId(), 999, owner, "Role", decimal("1")));
        assertThrows(EntityNotFoundException.class, () -> useCase.deleteRole(vault.getId(), 999, owner));
        MemberRole role = useCase.createRole(vault.getId(), owner, "Role", decimal("1"));
        assertThrows(ValidationException.class, () -> useCase.createMember(vault.getId(), owner, "", null, role.getId()));
        assertThrows(ValidationException.class,
                () -> useCase.createMember(vault.getId(), owner, "N", "not-an-email", role.getId()));
        assertThrows(EntityNotFoundException.class, () -> useCase.createMember(vault.getId(), owner, "N", null, 999));
        assertThrows(EntityNotFoundException.class, () -> useCase.getRole(999, role.getId(), owner));
        var member = useCase.createMember(vault.getId(), owner, "N", null, role.getId());
        assertThrows(ValidationException.class, () -> useCase.updateMember(vault.getId(), member.getId(),
                owner, "", null, role.getId()));
        assertThrows(ValidationException.class, () -> useCase.updateMember(vault.getId(), member.getId(),
                owner, "N", "bad-email", role.getId()));
        assertThrows(EntityNotFoundException.class, () -> useCase.updateMember(vault.getId(), member.getId(),
                owner, "N", null, 999));
        assertThrows(EntityNotFoundException.class, () -> useCase.getMember(999, member.getId(), owner));
        assertThrows(EntityNotFoundException.class, () -> useCase.deleteMember(vault.getId(), 999, owner));
        assertThrows(EntityNotFoundException.class, () -> useCase.listMembers(vault.getId(), other));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
