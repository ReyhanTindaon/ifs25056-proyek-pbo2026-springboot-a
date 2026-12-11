package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.Vault;

import java.util.List;

public interface IVaultRepository extends IRepository<Vault, Integer> {
    List<Vault> findByUserId(int userId);

    Vault saveNew(Vault vault);
}
