package org.delcom.ifs25056springboot.domain.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class Contribution {
    private final int id;
    private final int vaultId;
    private final int memberId;
    private ContributionType type;
    private LocalDate date;
    private BigDecimal hours;
    private BigDecimal amount;
    private String description;
    private String evidencePath;
    private ContributionStatus status;
    private final LocalDateTime createdAt;

    public Contribution(int id, int vaultId, int memberId, ContributionType type, LocalDate date, BigDecimal hours,
                        BigDecimal amount, String description, String evidencePath, ContributionStatus status,
                        LocalDateTime createdAt) {
        this.id = id;
        this.vaultId = vaultId;
        this.memberId = memberId;
        this.type = type;
        this.date = date;
        this.hours = hours == null ? null : hours.setScale(2, RoundingMode.HALF_UP);
        this.amount = amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
        this.description = description;
        this.evidencePath = evidencePath;
        this.status = status;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public int getVaultId() { return vaultId; }
    public int getMemberId() { return memberId; }
    public ContributionType getType() { return type; }
    public LocalDate getDate() { return date; }
    public BigDecimal getHours() { return hours; }
    public BigDecimal getAmount() { return amount; }
    public String getDescription() { return description; }
    public String getEvidencePath() { return evidencePath; }
    public ContributionStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }

    public void update(ContributionType type, LocalDate date, BigDecimal hours, BigDecimal amount,
                       String description, String evidencePath) {
        this.type = type;
        this.date = date;
        this.hours = hours == null ? null : hours.setScale(2, RoundingMode.HALF_UP);
        this.amount = amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
        this.description = description;
        this.evidencePath = evidencePath;
    }

    public void changeStatus(ContributionStatus status) {
        this.status = status;
    }
}
