package org.delcom.ifs25056springboot.domain.entity;

import java.time.LocalDateTime;

public class ContributionReview {
    private final int id;
    private final int contributionId;
    private final int reviewerMemberId;
    private final ReviewDecision decision;
    private final String note;
    private final LocalDateTime createdAt;

    public ContributionReview(int id, int contributionId, int reviewerMemberId, ReviewDecision decision,
                              String note, LocalDateTime createdAt) {
        this.id = id;
        this.contributionId = contributionId;
        this.reviewerMemberId = reviewerMemberId;
        this.decision = decision;
        this.note = note;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public int getContributionId() { return contributionId; }
    public int getReviewerMemberId() { return reviewerMemberId; }
    public ReviewDecision getDecision() { return decision; }
    public String getNote() { return note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
