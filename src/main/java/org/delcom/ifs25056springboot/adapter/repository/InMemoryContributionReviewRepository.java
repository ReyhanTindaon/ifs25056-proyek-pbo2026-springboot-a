package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.repository.IContributionReviewRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public class InMemoryContributionReviewRepository implements IContributionReviewRepository {
    private final InMemoryRepository<ContributionReview, Integer> repository =
            new InMemoryRepository<>(ContributionReview::getId);
    private final AtomicInteger nextId = new AtomicInteger(1);

    @Override public List<ContributionReview> findAll() { return repository.findAll(); }
    @Override public Optional<ContributionReview> findById(Integer id) { return repository.findById(id); }
    @Override public ContributionReview save(ContributionReview review) { return repository.save(review); }
    @Override public boolean deleteById(Integer id) { return repository.deleteById(id); }
    @Override public void update(ContributionReview review) {
        throw new UnsupportedOperationException("Jejak audit review tidak dapat diubah");
    }
    @Override public List<ContributionReview> findBy(Predicate<ContributionReview> predicate) {
        return repository.findBy(predicate);
    }
    @Override public List<ContributionReview> findByContributionId(int contributionId) {
        return repository.findBy(review -> review.getContributionId() == contributionId);
    }
    @Override public Optional<ContributionReview> findByContributionAndReviewer(int contributionId,
                                                                                int reviewerMemberId) {
        return repository.findBy(review -> review.getContributionId() == contributionId
                && review.getReviewerMemberId() == reviewerMemberId).stream().findFirst();
    }
    @Override public ContributionReview saveNew(ContributionReview review) {
        if (findByContributionAndReviewer(review.getContributionId(), review.getReviewerMemberId()).isPresent()) {
            throw new IllegalStateException("Anggota ini sudah meninjau kontribusi");
        }
        return save(new ContributionReview(nextId.getAndIncrement(), review.getContributionId(),
                review.getReviewerMemberId(), review.getDecision(), review.getNote(), review.getCreatedAt()));
    }
    @Override public void deleteByContributionId(int contributionId) {
        findByContributionId(contributionId).forEach(review -> deleteById(review.getId()));
    }
}
