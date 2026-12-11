package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultGuardianApproval;

import java.util.List;
import java.util.Optional;

public interface IVaultGuardianApprovalRepository {
    List<VaultGuardianApproval> findByVaultId(int vaultId);

    Optional<VaultGuardianApproval> findByVaultAndMember(int vaultId, int memberId);

    VaultGuardianApproval saveNew(VaultGuardianApproval approval);

    void deleteByVaultId(int vaultId);
}
