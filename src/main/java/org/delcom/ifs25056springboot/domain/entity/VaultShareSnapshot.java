package org.delcom.ifs25056springboot.domain.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public record VaultShareSnapshot(int vaultId, int memberId, BigDecimal percent, LocalDateTime createdAt) {
    public VaultShareSnapshot {
        percent = percent.setScale(2, RoundingMode.HALF_UP);
    }
}
