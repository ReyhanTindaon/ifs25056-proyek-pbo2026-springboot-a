package org.delcom.ifs25056springboot.domain.entity;

import java.time.LocalDateTime;

public record VaultGuardianApproval(int vaultId, int memberId, LocalDateTime createdAt) {
}
