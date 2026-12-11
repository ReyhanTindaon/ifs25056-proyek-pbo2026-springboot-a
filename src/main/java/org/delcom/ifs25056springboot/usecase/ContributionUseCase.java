package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.adapter.storage.FileStorage;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;
import org.delcom.ifs25056springboot.domain.repository.IContributionReviewRepository;
import org.delcom.ifs25056springboot.domain.repository.IMemberRoleRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultMemberRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ContributionUseCase {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private final IContributionRepository contributions;
    private final IContributionReviewRepository reviews;
    private final VaultUseCase vaultUseCase;
    private final IVaultMemberRepository members;
    private final IMemberRoleRepository roles;
    private final FileStorage fileStorage;
    private final Clock clock;
    private final EquityCalculator calculator;

    public ContributionUseCase(IContributionRepository contributions, IContributionReviewRepository reviews,
                               VaultUseCase vaultUseCase, IVaultMemberRepository members,
                               IMemberRoleRepository roles, FileStorage fileStorage, Clock clock,
                               EquityCalculator calculator) {
        this.contributions = contributions;
        this.reviews = reviews;
        this.vaultUseCase = vaultUseCase;
        this.members = members;
        this.roles = roles;
        this.fileStorage = fileStorage;
        this.clock = clock;
        this.calculator = calculator;
    }

    public Contribution record(int vaultId, User actor, int memberId, ContributionInput input) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        requireEquityMutable(vault);
        VaultMember member = requireMember(vaultId, memberId);
        validate(input);
        String evidencePath = saveEvidence(input);
        Contribution candidate = new Contribution(0, vault.getId(), member.getId(), input.type(), input.date(),
                input.hours(), input.amount(), clean(input.description()), evidencePath, ContributionStatus.PENDING,
                LocalDateTime.now(clock));
        try {
            return contributions.saveNew(candidate);
        } catch (RuntimeException exception) {
            if (evidencePath != null) {
                fileStorage.delete(evidencePath);
            }
            throw exception;
        }
    }

    public Contribution update(int vaultId, int contributionId, User actor, int memberId, ContributionInput input) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        requireEquityMutable(vault);
        Contribution contribution = requireContribution(vaultId, contributionId);
        requireMember(vaultId, memberId);
        requirePending(contribution);
        validate(input);
        String oldEvidence = contribution.getEvidencePath();
        ContributionType oldType = contribution.getType();
        LocalDate oldDate = contribution.getDate();
        BigDecimal oldHours = contribution.getHours();
        BigDecimal oldAmount = contribution.getAmount();
        String oldDescription = contribution.getDescription();
        String newEvidence = input.evidence() == null ? oldEvidence : saveEvidence(input);
        contribution.update(input.type(), input.date(), input.hours(), input.amount(), clean(input.description()),
                newEvidence);
        try {
            contributions.update(contribution);
        } catch (RuntimeException exception) {
            contribution.update(oldType, oldDate, oldHours, oldAmount, oldDescription, oldEvidence);
            if (input.evidence() != null) {
                fileStorage.delete(newEvidence);
            }
            throw exception;
        }
        if (input.evidence() != null && oldEvidence != null && !oldEvidence.equals(newEvidence)) {
            fileStorage.delete(oldEvidence);
        }
        return contribution;
    }

    public void delete(int vaultId, int contributionId, User actor) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        requireEquityMutable(vault);
        Contribution contribution = requireContribution(vaultId, contributionId);
        requirePending(contribution);
        reviews.deleteByContributionId(contributionId);
        contributions.deleteById(contributionId);
        if (contribution.getEvidencePath() != null) {
            fileStorage.delete(contribution.getEvidencePath());
        }
    }

    public ContributionReview review(int vaultId, int contributionId, User actor, int reviewerMemberId,
                                     ReviewDecision decision, String note) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        requireEquityMutable(vault);
        Contribution contribution = requireContribution(vaultId, contributionId);
        requirePending(contribution);
        if (decision == null) {
            throw new ValidationException("Keputusan review wajib dipilih");
        }
        VaultMember reviewer = requireMember(vaultId, reviewerMemberId);
        if (reviewer.getId() == contribution.getMemberId()) {
            throw new ValidationException("Pencatat kontribusi tidak dapat meninjau kontribusinya sendiri");
        }
        if (reviews.findByContributionAndReviewer(contributionId, reviewerMemberId).isPresent()) {
            throw new ValidationException("Anggota ini sudah meninjau kontribusi");
        }

        ContributionReview review = reviews.saveNew(new ContributionReview(0, contributionId, reviewerMemberId,
                decision, clean(note), LocalDateTime.now(clock)));
        if (decision == ReviewDecision.REJECT) {
            contribution.changeStatus(ContributionStatus.REJECTED);
            contributions.update(contribution);
            return review;
        }

        long approvals = new ArrayList<>(reviews.findByContributionId(contributionId)).stream()
                .filter(item -> item.getDecision() == ReviewDecision.APPROVE).count();
        if (approvals >= vault.getRequiredApprovals()) {
            contribution.changeStatus(ContributionStatus.VERIFIED);
            contributions.update(contribution);
        }
        return review;
    }

    public List<Contribution> list(int vaultId, User actor, ContributionType type, ContributionStatus status,
                                   Integer memberId) {
        vaultUseCase.getVault(vaultId, actor);
        if (memberId != null) {
            requireMember(vaultId, memberId);
        }
        return contributions.findByVaultId(vaultId).stream()
                .filter(item -> type == null || item.getType() == type)
                .filter(item -> status == null || item.getStatus() == status)
                .filter(item -> memberId == null || item.getMemberId() == memberId)
                .toList();
    }

    public List<ContributionReview> auditTrail(int vaultId, int contributionId, User actor) {
        vaultUseCase.getVault(vaultId, actor);
        requireContribution(vaultId, contributionId);
        return reviews.findByContributionId(contributionId);
    }

    public List<MemberSummary> summarize(int vaultId, User actor, ContributionType type,
                                         ContributionStatus status, Integer memberId) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        List<VaultMember> vaultMembers = vaultUseCase.listMembers(vaultId, actor);
        if (memberId != null) {
            requireMember(vaultId, memberId);
        }
        List<Contribution> filtered = list(vaultId, actor, type, status, memberId);
        RiskWeights weights = vault.getRiskWeights();
        List<MemberSummary> result = new ArrayList<>();
        for (VaultMember member : vaultMembers) {
            if (memberId != null && member.getId() != memberId) {
                continue;
            }
            BigDecimal hours = ZERO;
            BigDecimal capital = ZERO;
            BigDecimal ip = ZERO;
            BigDecimal weighted = ZERO;
            int pending = 0;
            MemberRole role = roles.findById(member.getRoleId())
                    .orElseThrow(() -> new EntityNotFoundException(member.getRoleId(), "Peran"));
            for (Contribution contribution : filtered) {
                if (contribution.getMemberId() != member.getId()) {
                    continue;
                }
                if (contribution.getStatus() == ContributionStatus.PENDING) {
                    pending++;
                }
                if (contribution.getStatus() != ContributionStatus.VERIFIED) {
                    continue;
                }
                ContributionType contributionType = contribution.getType();
                if (contributionType == null) {
                    throw new IllegalStateException("Jenis kontribusi tersimpan tidak valid");
                }
                if (contributionType == ContributionType.HOURS) {
                    hours = hours.add(contribution.getHours());
                    weighted = weighted.add(contribution.getHours().multiply(role.getHourlyRate())
                            .multiply(weights.getHours()));
                } else if (contributionType == ContributionType.CAPITAL) {
                    capital = capital.add(contribution.getAmount());
                    weighted = weighted.add(contribution.getAmount().multiply(weights.getCapital()));
                } else {
                    ip = ip.add(contribution.getAmount());
                    weighted = weighted.add(contribution.getAmount().multiply(weights.getIp()));
                }
            }
            result.add(new MemberSummary(member.getId(), member.getName(), money(hours), money(capital), money(ip),
                    money(weighted), pending));
        }
        return List.copyOf(result);
    }

    public List<EquityCalculator.Allocation> calculateEquity(int vaultId, User actor) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        List<VaultMember> vaultMembers = vaultUseCase.listMembers(vaultId, actor);
        List<MemberRole> vaultRoles = vaultUseCase.listRoles(vaultId, actor);
        return calculator.calculate(vaultMembers, vaultRoles, contributions.findByVaultId(vaultId),
                vault.getRiskWeights(), vault.getRoyaltyPoolPercent(), vault.getRoyaltyRevenue());
    }

    public List<EquityCalculator.Allocation> calculateEquity(int vaultId, User actor, RiskWeights weights,
                                                              BigDecimal poolPercent, BigDecimal revenue,
                                                              Map<Integer, BigDecimal> hourlyRateOverrides) {
        Vault vault = vaultUseCase.getVault(vaultId, actor);
        return calculator.calculate(vaultUseCase.listMembers(vaultId, actor),
                vaultUseCase.listRoles(vaultId, actor), contributions.findByVaultId(vaultId), weights,
                poolPercent, revenue, hourlyRateOverrides);
    }

    public Contribution get(int vaultId, int contributionId, User actor) {
        vaultUseCase.getVault(vaultId, actor);
        return requireContribution(vaultId, contributionId);
    }

    private Contribution requireContribution(int vaultId, int contributionId) {
        Contribution contribution = contributions.findById(contributionId)
                .orElseThrow(() -> new EntityNotFoundException(contributionId, "Kontribusi"));
        if (contribution.getVaultId() != vaultId) {
            throw new EntityNotFoundException(contributionId, "Kontribusi");
        }
        return contribution;
    }

    private VaultMember requireMember(int vaultId, int memberId) {
        VaultMember member = members.findById(memberId)
                .orElseThrow(() -> new EntityNotFoundException(memberId, "Anggota"));
        if (member.getVaultId() != vaultId) {
            throw new EntityNotFoundException(memberId, "Anggota");
        }
        return member;
    }

    private void validate(ContributionInput input) {
        if (input == null || input.type() == null || input.date() == null) {
            throw new ValidationException("Jenis dan tanggal kontribusi wajib diisi");
        }
        if (input.date().isAfter(LocalDate.now(clock))) {
            throw new ValidationException("Tanggal kontribusi tidak boleh di masa depan");
        }
        if (input.type() == ContributionType.HOURS) {
            if (input.hours() == null || input.hours().setScale(2, RoundingMode.HALF_UP).signum() <= 0
                    || input.hours().compareTo(new BigDecimal("24")) > 0 || input.amount() != null) {
                throw new ValidationException("Kontribusi jam harus lebih dari 0 dan maksimal 24 jam");
            }
        } else if (input.amount() == null || input.amount().setScale(2, RoundingMode.HALF_UP).signum() <= 0
                || input.hours() != null) {
            throw new ValidationException("Kontribusi modal atau IP harus memiliki nominal lebih dari 0");
        }
        if (input.description() != null && input.description().length() > 2000) {
            throw new ValidationException("Deskripsi maksimal 2000 karakter");
        }
        if ((input.evidence() == null) != (input.contentType() == null)) {
            throw new ValidationException("Data bukti dan jenis konten harus diberikan bersama");
        }
    }

    private static void requireEquityMutable(Vault vault) {
        if (vault.getStatus() != VaultStatus.DRAFT) {
            throw new ValidationException("Kontribusi tidak dapat diubah setelah kapsul disegel");
        }
    }

    private String saveEvidence(ContributionInput input) {
        return input.evidence() == null ? null : fileStorage.save(input.evidence(), input.contentType());
    }

    private static void requirePending(Contribution contribution) {
        if (contribution.getStatus() != ContributionStatus.PENDING) {
            throw new ValidationException("Kontribusi hanya dapat diubah saat berstatus PENDING");
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public record ContributionInput(ContributionType type, LocalDate date, BigDecimal hours, BigDecimal amount,
                                    String description, byte[] evidence, String contentType) { }

    public record MemberSummary(int memberId, String memberName, BigDecimal verifiedHours,
                                BigDecimal verifiedCapital, BigDecimal verifiedIp,
                                BigDecimal weightedValue, int pendingCount) { }
}
