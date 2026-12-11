package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.Contribution;

import java.util.List;

public interface IContributionRepository extends IRepository<Contribution, Integer> {
    List<Contribution> findByVaultId(int vaultId);

    Contribution saveNew(Contribution contribution);
}
