package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;

import java.util.List;

public interface IVaultShareSnapshotRepository {
    List<VaultShareSnapshot> findByVaultId(int vaultId);

    void replaceForVault(int vaultId, List<VaultShareSnapshot> snapshots);

    void deleteByVaultId(int vaultId);
}
