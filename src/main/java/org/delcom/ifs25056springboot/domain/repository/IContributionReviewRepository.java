package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.ContributionReview;

import java.util.List;
import java.util.Optional;

public interface IContributionReviewRepository extends IRepository<ContributionReview, Integer> {
    List<ContributionReview> findByContributionId(int contributionId);

    Optional<ContributionReview> findByContributionAndReviewer(int contributionId, int reviewerMemberId);

    ContributionReview saveNew(ContributionReview review);

    void deleteByContributionId(int contributionId);
}
