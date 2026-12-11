package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IMemberRoleRepository;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultMemberRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultMessageRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** Business operations and access control for vaults and their members. */
public class VaultUseCase {
    private final IVaultRepository vaults;
    private final IMemberRoleRepository roles;
    private final IVaultMemberRepository members;
    private final IVaultMessageRepository messages;
    private final IUserRepository users;
    private final Clock clock;

    public VaultUseCase(IVaultRepository vaults, IMemberRoleRepository roles, IVaultMemberRepository members,
                        IVaultMessageRepository messages, IUserRepository users) {
        this(vaults, roles, members, messages, users, Clock.systemDefaultZone());
    }

    public VaultUseCase(IVaultRepository vaults, IMemberRoleRepository roles, IVaultMemberRepository members,
                        IVaultMessageRepository messages, IUserRepository users, Clock clock) {
        this.vaults = vaults;
        this.roles = roles;
        this.members = members;
        this.messages = messages;
        this.users = users;
        this.clock = clock;
    }

    public List<Vault> listVaults(User actor) {
        requireActor(actor);
        return actor.isAdmin() ? vaults.findAll() : vaults.findByUserId(actor.getId());
    }

    public Vault getVault(int vaultId, User actor) {
        return accessibleVault(vaultId, actor);
    }

    public Vault createVault(User actor, String name, String description) {
        requireActor(actor);
        validateName(name, "Nama kapsul");
        return vaults.saveNew(new Vault(0, actor.getId(), name.strip(), clean(description), VaultStatus.DRAFT,
                BigDecimal.ZERO, BigDecimal.ZERO, 1, LocalDateTime.now(), new RiskWeights()));
    }

    public Vault updateVault(int vaultId, User actor, String name, String description, VaultStatus status,
                             int requiredApprovals) {
        Vault vault = accessibleVault(vaultId, actor);
        validateName(name, "Nama kapsul");
        if (status == null || requiredApprovals < 1) {
            throw new ValidationException("Status dan jumlah persetujuan minimal 1 wajib diisi");
        }
        if (status != vault.getStatus()) {
            throw new ValidationException("Perubahan status kapsul harus melalui proses yang sesuai");
        }
        vault.updateDetails(name.strip(), clean(description));
        vault.changeStatus(status);
        setRequiredApprovals(vault, requiredApprovals);
        vaults.update(vault);
        return vault;
    }

    public void deleteVault(int vaultId, User actor) {
        Vault vault = accessibleVault(vaultId, actor);
        members.deleteByVaultId(vaultId);
        for (MemberRole role : roles.findByVaultId(vaultId)) {
            roles.deleteById(role.getId());
        }
        vaults.deleteById(vault.getId());
    }

    public Vault updateCalculatorSettings(int vaultId, User actor, RiskWeights weights, BigDecimal poolPercent,
                                          BigDecimal revenue) {
        Vault vault = accessibleVault(vaultId, actor);
        requireDraft(vault);
        validateWeights(weights);
        validatePool(poolPercent);
        validateRevenue(revenue);
        vault.updateCalculatorSettings(weights, poolPercent, revenue);
        vaults.update(vault);
        return vault;
    }

    public List<MemberRole> listRoles(int vaultId, User actor) {
        accessibleVault(vaultId, actor);
        return roles.findByVaultId(vaultId);
    }

    public MemberRole createRole(int vaultId, User actor, String name, BigDecimal hourlyRate) {
        requireDraft(accessibleVault(vaultId, actor));
        validateName(name, "Nama peran");
        validateMoney(hourlyRate, "Tarif per jam");
        return roles.saveNew(new MemberRole(0, vaultId, name.strip(), hourlyRate));
    }

    public MemberRole updateRole(int vaultId, int roleId, User actor, String name, BigDecimal hourlyRate) {
        requireDraft(accessibleVault(vaultId, actor));
        MemberRole role = ownedRole(vaultId, roleId);
        validateName(name, "Nama peran");
        validateMoney(hourlyRate, "Tarif per jam");
        role.update(name.strip(), hourlyRate);
        roles.update(role);
        return role;
    }

    public void deleteRole(int vaultId, int roleId, User actor) {
        requireDraft(accessibleVault(vaultId, actor));
        ownedRole(vaultId, roleId);
        members.deleteByRoleId(roleId);
        roles.deleteById(roleId);
    }

    public List<VaultMember> listMembers(int vaultId, User actor) {
        accessibleVault(vaultId, actor);
        return members.findByVaultId(vaultId);
    }

    public VaultMember createMember(int vaultId, User actor, String name, String email, int roleId) {
        requireDraft(accessibleVault(vaultId, actor));
        validateName(name, "Nama anggota");
        validateEmail(email);
        ownedRole(vaultId, roleId);
        return members.saveNew(new VaultMember(0, vaultId, name.strip(), clean(email), roleId));
    }

    public VaultMember updateMember(int vaultId, int memberId, User actor, String name, String email, int roleId) {
        requireDraft(accessibleVault(vaultId, actor));
        VaultMember member = ownedMember(vaultId, memberId);
        validateName(name, "Nama anggota");
        validateEmail(email);
        ownedRole(vaultId, roleId);
        member.update(name.strip(), clean(email), roleId);
        members.update(member);
        return member;
    }

    public void deleteMember(int vaultId, int memberId, User actor) {
        requireDraft(accessibleVault(vaultId, actor));
        ownedMember(vaultId, memberId);
        members.deleteById(memberId);
    }

    public Vault seal(int vaultId, User actor) {
        Vault vault = accessibleVault(vaultId, actor);
        requireDraft(vault);
        if (members.findByVaultId(vaultId).isEmpty()) {
            throw new ValidationException("Tambahkan minimal satu anggota sebelum menyegel kapsul");
        }
        if (messages.findByVaultId(vaultId).isEmpty()) {
            throw new ValidationException("Tulis minimal satu pesan sebelum menyegel kapsul");
        }
        validateReleaseCondition(vault, vaultId);
        vault.seal(LocalDateTime.now(clock));
        vaults.update(vault);
        return vault;
    }

    public VaultMember markMemberLeft(int vaultId, int memberId, User actor) {
        accessibleVault(vaultId, actor);
        VaultMember member = ownedMember(vaultId, memberId);
        if (member.getStatus() != VaultMemberStatus.ACTIVE || !members.markLeft(memberId)) {
            throw new ValidationException("Anggota sudah berstatus keluar");
        }
        member.markLeft();
        return member;
    }

    public MemberRole getRole(int vaultId, int roleId, User actor) {
        accessibleVault(vaultId, actor);
        return ownedRole(vaultId, roleId);
    }

    public VaultMember getMember(int vaultId, int memberId, User actor) {
        accessibleVault(vaultId, actor);
        return ownedMember(vaultId, memberId);
    }

    private Vault accessibleVault(int vaultId, User actor) {
        requireActor(actor);
        Vault vault = vaults.findById(vaultId)
                .orElseThrow(() -> new EntityNotFoundException(vaultId, "Kapsul"));
        if (!actor.isAdmin() && vault.getUserId() != actor.getId()) {
            throw new EntityNotFoundException(vaultId, "Kapsul");
        }
        return vault;
    }

    private MemberRole ownedRole(int vaultId, int roleId) {
        MemberRole role = roles.findById(roleId)
                .orElseThrow(() -> new EntityNotFoundException(roleId, "Peran"));
        if (role.getVaultId() != vaultId) {
            throw new EntityNotFoundException(roleId, "Peran");
        }
        return role;
    }

    private VaultMember ownedMember(int vaultId, int memberId) {
        VaultMember member = members.findById(memberId)
                .orElseThrow(() -> new EntityNotFoundException(memberId, "Anggota"));
        if (member.getVaultId() != vaultId) {
            throw new EntityNotFoundException(memberId, "Anggota");
        }
        return member;
    }

    private void requireActor(User actor) {
        if (actor == null || users.findById(actor.getId()).isEmpty()) {
            throw new ValidationException("Sesi pengguna tidak valid");
        }
    }

    private static void requireDraft(Vault vault) {
        if (vault.getStatus() != VaultStatus.DRAFT) {
            throw new ValidationException("Ekuitas hanya dapat diubah saat kapsul berstatus DRAFT");
        }
    }

    private void validateReleaseCondition(Vault vault, int vaultId) {
        ReleaseCondition condition = vault.getReleaseCondition();
        if (condition == null || condition.type() == null) {
            throw new ValidationException("Atur kondisi rilis yang valid sebelum menyegel kapsul");
        }
        if (condition.type() == ReleaseCondition.Type.DATE) {
            if (condition.releaseAt() == null) {
                throw new ValidationException("Tanggal dan waktu rilis wajib diisi");
            }
        } else if (condition.type() == ReleaseCondition.Type.INACTIVITY) {
            if (condition.inactivityDays() == null || condition.inactivityDays() < 1
                    || condition.inactivityDays() > 365) {
                throw new ValidationException("Masa tidak aktif harus antara 1 dan 365 hari");
            }
        } else {
            long guardianCount = members.findByVaultId(vaultId).stream()
                    .filter(member -> member.getStatus() == VaultMemberStatus.ACTIVE)
                    .filter(member -> roles.findById(member.getRoleId())
                            .map(VaultUseCase::isGuardianRole).orElse(false))
                    .count();
            if (condition.requiredApprovals() == null || condition.requiredApprovals() < 1
                    || condition.requiredApprovals() > guardianCount) {
                throw new ValidationException("Jumlah persetujuan wajib sesuai jumlah wali aktif");
            }
        }
    }

    private static boolean isGuardianRole(MemberRole role) {
        return role.getName().equalsIgnoreCase("Wali") || role.getName().equalsIgnoreCase("Executor");
    }

    private static void validateName(String name, String label) {
        if (name == null || name.isBlank()) {
            throw new ValidationException(label + " tidak boleh kosong");
        }
    }

    private static void validateEmail(String email) {
        if (email != null && !email.isBlank()
                && !email.strip().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ValidationException("Format email anggota tidak valid");
        }
    }

    private static void validateMoney(BigDecimal value, String label) {
        if (value == null || value.signum() < 0) {
            throw new ValidationException(label + " tidak boleh negatif atau kosong");
        }
    }

    private static void validatePool(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.compareTo(new BigDecimal("100")) > 0) {
            throw new ValidationException("Persentase pool royalti harus antara 0 dan 100");
        }
    }

    private static void validateRevenue(BigDecimal value) {
        validateMoney(value, "Pendapatan royalti");
    }

    private static void validateWeights(RiskWeights weights) {
        if (weights == null) {
            throw new ValidationException("Bobot risiko wajib diisi");
        }
    }

    private static void setRequiredApprovals(Vault vault, int approvals) {
        vault.setRequiredApprovals(approvals);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
