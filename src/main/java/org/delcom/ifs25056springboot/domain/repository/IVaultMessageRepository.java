package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultMessage;

import java.util.List;

public interface IVaultMessageRepository extends IRepository<VaultMessage, Integer> {
    List<VaultMessage> findByVaultId(int vaultId);

    VaultMessage saveNew(VaultMessage message);
}
