package org.delcom.ifs25056springboot.domain.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class MemberRole {
    private final int id;
    private final int vaultId;
    private String name;
    private BigDecimal hourlyRate;

    public MemberRole(int id, int vaultId, String name, BigDecimal hourlyRate) {
        this.id = id;
        this.vaultId = vaultId;
        this.name = name;
        this.hourlyRate = hourlyRate == null ? BigDecimal.ZERO.setScale(2)
                : hourlyRate.setScale(2, RoundingMode.HALF_UP);
    }

    public int getId() { return id; }
    public int getVaultId() { return vaultId; }
    public String getName() { return name; }
    public BigDecimal getHourlyRate() { return hourlyRate; }

    public void update(String name, BigDecimal hourlyRate) {
        this.name = name;
        this.hourlyRate = hourlyRate.setScale(2, RoundingMode.HALF_UP);
    }
}
