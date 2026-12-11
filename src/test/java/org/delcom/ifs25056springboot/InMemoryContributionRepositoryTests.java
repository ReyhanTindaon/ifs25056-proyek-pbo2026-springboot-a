package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionReviewRepository;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryContributionRepositoryTests {
    @Test
    void contributionRepositorySupportsCrudAndFiltering() {
        InMemoryContributionRepository repo = new InMemoryContributionRepository();
        Contribution first = repo.saveNew(contribution(4, 7, ContributionType.HOURS, "3", null));
        Contribution second = repo.save(contribution(4, 8, ContributionType.CAPITAL, null, "100"));
        assertEquals(2, repo.findAll().size());
        assertEquals(2, repo.findByVaultId(4).size());
        assertTrue(repo.findByVaultId(99).isEmpty());
        assertEquals(1, repo.findBy(c -> c.getType() == ContributionType.HOURS).size());
        assertTrue(repo.findById(-1).isEmpty());
        assertEquals(7, repo.findById(first.getId()).orElseThrow().getMemberId());
        first.changeStatus(ContributionStatus.VERIFIED);
        first.update(ContributionType.HOURS, LocalDate.of(2026, 12, 1), new BigDecimal("4"), null,
                "Updated", "proof.png");
        repo.update(first);
        assertEquals("Updated", repo.findById(first.getId()).orElseThrow().getDescription());
        second.update(ContributionType.IP, LocalDate.of(2026, 12, 2), null, new BigDecimal("125"),
                "Updated amount", null);
        repo.update(second);
        assertEquals(new BigDecimal("125.00"), repo.findById(second.getId()).orElseThrow().getAmount());
        assertTrue(repo.deleteById(second.getId()));
        assertFalse(repo.deleteById(second.getId()));
    }

    @Test
    void reviewRepositorySupportsImmutableAuditCrud() {
        InMemoryContributionReviewRepository repo = new InMemoryContributionReviewRepository();
        ContributionReview first = repo.saveNew(review(8, 2, ReviewDecision.APPROVE));
        ContributionReview second = repo.save(review(8, 3, ReviewDecision.REJECT));
        assertEquals(2, repo.findAll().size());
        assertEquals(2, repo.findByContributionId(8).size());
        assertEquals(1, repo.findBy(r -> r.getDecision() == ReviewDecision.APPROVE).size());
        assertEquals(first, repo.findByContributionAndReviewer(8, 2).orElseThrow());
        assertTrue(repo.findByContributionAndReviewer(8, 99).isEmpty());
        assertTrue(repo.findById(-1).isEmpty());
        assertThrows(IllegalStateException.class, () -> repo.saveNew(review(8, 2, ReviewDecision.REJECT)));
        assertThrows(UnsupportedOperationException.class, () -> repo.update(first));
        assertTrue(repo.deleteById(second.getId()));
        repo.deleteByContributionId(8);
        assertTrue(repo.findAll().isEmpty());
        assertFalse(repo.deleteById(first.getId()));
    }

    private static Contribution contribution(int vaultId, int memberId, ContributionType type,
                                             String hours, String amount) {
        return new Contribution(0, vaultId, memberId, type, LocalDate.of(2026, 12, 1),
                hours == null ? null : new BigDecimal(hours), amount == null ? null : new BigDecimal(amount),
                null, null, ContributionStatus.PENDING, LocalDateTime.of(2026, 12, 1, 10, 0));
    }

    private static ContributionReview review(int contributionId, int reviewerId, ReviewDecision decision) {
        return new ContributionReview(0, contributionId, reviewerId, decision, "note",
                LocalDateTime.of(2026, 12, 1, 10, 0));
    }
}
