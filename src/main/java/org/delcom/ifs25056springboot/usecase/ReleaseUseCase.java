package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultGuardianApproval;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;
import org.delcom.ifs25056springboot.domain.repository.IMemberRoleRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultMemberRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultShareSnapshotRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ReleaseUseCase {
    private static final Logger LOGGER = Logger.getLogger(ReleaseUseCase.class.getName());

    private final IVaultRepository vaults;
    private final IVaultMemberRepository members;
    private final IMemberRoleRepository roles;
    private final IContributionRepository contributions;
    private final IVaultGuardianApprovalRepository approvals;
    private final IVaultShareSnapshotRepository snapshots;
    private final VaultUseCase vaultUseCase;
    private final EquityCalculator calculator;
    private final Clock clock;

    public ReleaseUseCase(IVaultRepository vaults, IVaultMemberRepository members, IMemberRoleRepository roles,
                         IContributionRepository contributions, IVaultGuardianApprovalRepository approvals,
                         IVaultShareSnapshotRepository snapshots, VaultUseCase vaultUseCase,
                         EquityCalculator calculator, Clock clock) {
        this.vaults = vaults;
        this.members = members;
        this.roles = roles;
        this.contributions = contributions;
        this.approvals = approvals;
        this.snapshots = snapshots;
        this.vaultUseCase = vaultUseCase;
        this.calculator = calculator;
        this.clock = clock;
    }

    public Vault setCondition(int vaultId, User actor, ReleaseCondition condition) {
        Vault vault = vaultUseCase.getVault(vaultId, actor).copy();
        requireStatus(vault, VaultStatus.DRAFT, "Kondisi rilis hanya dapat diubah saat kapsul DRAFT");
        validateCondition(vaultId, actor, condition);
        vault.setReleaseCondition(condition);
        vaults.update(vault);
        return vault;
    }

    public Vault checkIn(int vaultId, User actor) {
        Vault vault = ownedVault(vaultId, actor).copy();
        requireStatus(vault, VaultStatus.SEALED, "Check-in hanya tersedia saat kapsul SEALED");
        if (vault.getReleaseCondition() == null
                || vault.getReleaseCondition().type() != ReleaseCondition.Type.INACTIVITY) {
            throw new ValidationException("Kapsul ini tidak menggunakan kondisi rilis ketidakaktifan");
        }
        vault.checkIn(LocalDateTime.now(clock));
        vaults.update(vault);
        return vault;
    }

    public VaultGuardianApproval approve(int vaultId, User actor, int guardianMemberId) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        requireStatus(vault, VaultStatus.SEALED, "Persetujuan wali hanya tersedia saat kapsul SEALED");
        if (vault.getReleaseCondition() == null
                || vault.getReleaseCondition().type() != ReleaseCondition.Type.GUARDIAN_APPROVAL) {
            throw new ValidationException("Kapsul ini tidak menggunakan persetujuan wali");
        }
        VaultMember guardian = vaultUseCase.getMember(vaultId, guardianMemberId, actor);
        if (guardian.getStatus() != VaultMemberStatus.ACTIVE
                || !isGuardian(vaultId, guardian, actor)) {
            throw new ValidationException("Hanya wali atau executor aktif yang dapat menyetujui");
        }
        if (approvals.findByVaultAndMember(vaultId, guardianMemberId).isPresent()) {
            throw new ValidationException("Wali ini sudah memberikan persetujuan");
        }
        return approvals.saveNew(new VaultGuardianApproval(vaultId, guardianMemberId, LocalDateTime.now(clock)));
    }

    public Vault cancel(int vaultId, User actor) {
        Vault vault = ownedVault(vaultId, actor).copy();
        requireStatus(vault, VaultStatus.SEALED, "Hanya kapsul SEALED yang dapat dibatalkan");
        vault.cancel();
        vaults.update(vault);
        return vault;
    }

    public List<Integer> evaluate(LocalDateTime now) {
        if (now == null) {
            throw new IllegalArgumentException("Waktu evaluasi wajib diisi");
        }
        List<Integer> releasedVaultIds = new ArrayList<>();
        for (Vault vault : vaults.findAll()) {
            if (vault.getStatus() != VaultStatus.SEALED) {
                continue;
            }
            try {
                if (isSatisfied(vault, now)) {
                    release(vault, now);
                    releasedVaultIds.add(vault.getId());
                }
            } catch (RuntimeException exception) {
                LOGGER.log(Level.SEVERE, "Gagal mengevaluasi kapsul rilis ID " + vault.getId(), exception);
            }
        }
        return List.copyOf(releasedVaultIds);
    }

    public List<Integer> evaluate() {
        return evaluate(LocalDateTime.now(clock));
    }

    public List<VaultGuardianApproval> listApprovals(int vaultId, User actor) {
        vaultUseCase.getVault(vaultId, actor);
        return approvals.findByVaultId(vaultId);
    }

    public List<VaultMember> listGuardians(int vaultId, User actor) {
        vaultUseCase.getVault(vaultId, actor);
        return members.findByVaultId(vaultId).stream()
                .filter(member -> member.getStatus() == VaultMemberStatus.ACTIVE)
                .filter(member -> isGuardian(vaultId, member, actor)).toList();
    }

    public List<VaultShareSnapshot> listSnapshots(int vaultId, User actor) {
        vaultUseCase.getVault(vaultId, actor);
        return snapshots.findByVaultId(vaultId);
    }

    public String statusLabel(int vaultId, User actor) {
        return switch (vaultUseCase.getVault(vaultId, actor).getStatus()) {
            case DRAFT -> "Draf";
            case SEALED -> "Tersegel";
            case RELEASED -> "Dirilis";
            case CANCELLED -> "Dibatalkan";
        };
    }

    public String progressText(int vaultId, User actor, LocalDateTime now) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        if (vault.getStatus() == VaultStatus.DRAFT) {
            return draftProgress(vaultId, vault, now);
        }
        if (vault.getStatus() == VaultStatus.RELEASED) {
            return "Pesan dan snapshot porsi telah dirilis.";
        }
        if (vault.getStatus() == VaultStatus.CANCELLED) {
            return "Kapsul ini telah dibatalkan.";
        }
        ReleaseCondition condition = vault.getReleaseCondition();
        if (condition == null) {
            return "Kondisi rilis kapsul belum tersedia.";
        }
        return switch (condition.type()) {
            case DATE -> remainingText(condition.releaseAt(), now, "Jadwal rilis");
            case INACTIVITY -> remainingText(vault.getLastCheckIn().plusDays(condition.inactivityDays()), now,
                    "Batas check-in");
            case GUARDIAN_APPROVAL -> approvals.findByVaultId(vaultId).size() + " dari "
                    + condition.requiredApprovals() + " persetujuan wali";
        };
    }

    private String draftProgress(int vaultId, Vault vault, LocalDateTime now) {
        ReleaseCondition condition = vault.getReleaseCondition();
        if (condition == null) {
            return "Atur kondisi rilis sebelum menyegel kapsul.";
        }
        return switch (condition.type()) {
            case DATE -> remainingText(condition.releaseAt(), now, "Jadwal rilis");
            case INACTIVITY -> "Check-in dimulai saat kapsul disegel.";
            case GUARDIAN_APPROVAL -> approvals.findByVaultId(vaultId).size() + " dari "
                    + condition.requiredApprovals() + " persetujuan wali";
        };
    }

    private void validateCondition(int vaultId, User actor, ReleaseCondition condition) {
        if (condition == null || condition.type() == null) {
            throw new ValidationException("Kondisi rilis wajib dipilih");
        }
        if (condition.type() == ReleaseCondition.Type.DATE) {
            if (condition.releaseAt() == null || condition.inactivityDays() != null
                    || condition.requiredApprovals() != null) {
                throw new ValidationException("Tanggal dan waktu rilis tidak valid");
            }
        } else if (condition.type() == ReleaseCondition.Type.INACTIVITY) {
            if (condition.inactivityDays() == null || condition.inactivityDays() < 1
                    || condition.inactivityDays() > 365 || condition.releaseAt() != null
                    || condition.requiredApprovals() != null) {
                throw new ValidationException("Masa tidak aktif harus antara 1 dan 365 hari");
            }
        } else {
            int guardianCount = listGuardians(vaultId, actor).size();
            if (condition.requiredApprovals() == null || condition.requiredApprovals() < 1
                    || condition.requiredApprovals() > guardianCount || condition.releaseAt() != null
                    || condition.inactivityDays() != null) {
                throw new ValidationException("Ambang persetujuan harus antara 1 dan jumlah wali aktif");
            }
        }
    }

    private boolean isSatisfied(Vault vault, LocalDateTime now) {
        ReleaseCondition condition = vault.getReleaseCondition();
        if (condition == null) {
            throw new IllegalStateException("Kondisi rilis tidak ditemukan");
        }
        return switch (condition.type()) {
            case DATE -> condition.releaseAt() != null && !now.isBefore(condition.releaseAt());
            case INACTIVITY -> vault.getLastCheckIn() != null
                    && Duration.between(vault.getLastCheckIn(), now).compareTo(
                    Duration.ofDays(condition.inactivityDays())) > 0;
            case GUARDIAN_APPROVAL -> approvals.findByVaultId(vault.getId()).size()
                    >= condition.requiredApprovals();
        };
    }

    private void release(Vault vault, LocalDateTime now) {
        Vault releasing = vault.copy();
        List<VaultMember> vaultMembers = members.findByVaultId(vault.getId());
        List<VaultShareSnapshot> finalShares = calculator.calculate(vaultMembers,
                        roles.findByVaultId(vault.getId()), contributions.findByVaultId(vault.getId()),
                        vault.getRiskWeights(), vault.getRoyaltyPoolPercent(), vault.getRoyaltyRevenue()).stream()
                .map(allocation -> new VaultShareSnapshot(vault.getId(), allocation.memberId(),
                        allocation.sharePercent(), now)).toList();
        snapshots.replaceForVault(vault.getId(), finalShares);
        releasing.release(now);
        vaults.update(releasing);
    }

    private Vault ownedVault(int vaultId, User actor) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        if (vault.getUserId() != actor.getId()) {
            throw new EntityNotFoundException(vaultId, "Kapsul");
        }
        return vault;
    }

    private boolean isGuardian(int vaultId, VaultMember member, User actor) {
        MemberRole role = vaultUseCase.getRole(vaultId, member.getRoleId(), actor);
        return role.getName().equalsIgnoreCase("Wali") || role.getName().equalsIgnoreCase("Executor");
    }

    private static void requireStatus(Vault vault, VaultStatus expected, String message) {
        if (vault.getStatus() != expected) {
            throw new ValidationException(message);
        }
    }

    private static String remainingText(LocalDateTime deadline, LocalDateTime now, String label) {
        Duration remaining = Duration.between(now, deadline);
        if (remaining.isNegative() || remaining.isZero()) {
            return label + " tercapai; menunggu evaluasi penjadwal.";
        }
        long days = remaining.toDays();
        long hours = remaining.minusDays(days).toHours();
        return label + " dalam " + days + " hari " + hours + " jam.";
    }
}
