package org.delcom.ifs25056springboot.domain.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public class Vault {
    private final int id;
    private final int userId;
    private String name;
    private String description;
    private VaultStatus status;
    private BigDecimal royaltyPoolPercent;
    private BigDecimal royaltyRevenue;
    private int requiredApprovals;
    private final LocalDateTime createdAt;
    private RiskWeights riskWeights;
    private ReleaseCondition releaseCondition;
    private LocalDateTime lastCheckIn;
    private LocalDateTime releasedAt;

    public Vault(int id, int userId, String name, String description, VaultStatus status,
                 BigDecimal royaltyPoolPercent, BigDecimal royaltyRevenue, int requiredApprovals,
                 LocalDateTime createdAt, RiskWeights riskWeights) {
        this(id, userId, name, description, status, royaltyPoolPercent, royaltyRevenue, requiredApprovals,
                createdAt, riskWeights, null, null, null);
    }

    public Vault(int id, int userId, String name, String description, VaultStatus status,
                 BigDecimal royaltyPoolPercent, BigDecimal royaltyRevenue, int requiredApprovals,
                 LocalDateTime createdAt, RiskWeights riskWeights, ReleaseCondition releaseCondition,
                 LocalDateTime lastCheckIn, LocalDateTime releasedAt) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.description = description;
        this.status = status;
        this.royaltyPoolPercent = money(royaltyPoolPercent);
        this.royaltyRevenue = money(royaltyRevenue);
        this.requiredApprovals = requiredApprovals;
        this.createdAt = createdAt;
        this.riskWeights = riskWeights;
        this.releaseCondition = releaseCondition;
        this.lastCheckIn = lastCheckIn;
        this.releasedAt = releasedAt;
    }

    public int getId() { return id; }
    public int getUserId() { return userId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public VaultStatus getStatus() { return status; }
    public BigDecimal getRoyaltyPoolPercent() { return royaltyPoolPercent; }
    public BigDecimal getRoyaltyRevenue() { return royaltyRevenue; }
    public int getRequiredApprovals() { return requiredApprovals; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public RiskWeights getRiskWeights() { return riskWeights; }
    public ReleaseCondition getReleaseCondition() { return releaseCondition; }
    public LocalDateTime getLastCheckIn() { return lastCheckIn; }
    public LocalDateTime getReleasedAt() { return releasedAt; }

    public Vault copy() {
        return new Vault(id, userId, name, description, status, royaltyPoolPercent, royaltyRevenue,
                requiredApprovals, createdAt, riskWeights, releaseCondition, lastCheckIn, releasedAt);
    }

    public void updateDetails(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public void changeStatus(VaultStatus status) {
        this.status = status;
    }

    public void setReleaseCondition(ReleaseCondition releaseCondition) {
        this.releaseCondition = releaseCondition;
    }

    public void seal(LocalDateTime now) {
        if (status != VaultStatus.DRAFT) {
            throw new IllegalStateException("Hanya kapsul DRAFT yang dapat disegel");
        }
        status = VaultStatus.SEALED;
        lastCheckIn = now;
    }

    public void checkIn(LocalDateTime now) {
        if (status != VaultStatus.SEALED) {
            throw new IllegalStateException("Check-in hanya tersedia saat kapsul tersegel");
        }
        lastCheckIn = now;
    }

    public void release(LocalDateTime now) {
        if (status != VaultStatus.SEALED) {
            throw new IllegalStateException("Hanya kapsul tersegel yang dapat dirilis");
        }
        status = VaultStatus.RELEASED;
        releasedAt = now;
    }

    public void cancel() {
        if (status != VaultStatus.SEALED) {
            throw new IllegalStateException("Hanya kapsul tersegel yang dapat dibatalkan");
        }
        status = VaultStatus.CANCELLED;
    }

    public void setRequiredApprovals(int requiredApprovals) {
        this.requiredApprovals = requiredApprovals;
    }

    public void updateCalculatorSettings(RiskWeights weights, BigDecimal poolPercent, BigDecimal revenue) {
        this.riskWeights = weights;
        this.royaltyPoolPercent = money(poolPercent);
        this.royaltyRevenue = money(revenue);
    }

    private static BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : value.setScale(2, RoundingMode.HALF_UP);
    }
}
