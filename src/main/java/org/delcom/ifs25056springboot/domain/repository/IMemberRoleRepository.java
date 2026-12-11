package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.MemberRole;

import java.util.List;

public interface IMemberRoleRepository extends IRepository<MemberRole, Integer> {
    List<MemberRole> findByVaultId(int vaultId);

    MemberRole saveNew(MemberRole role);
}
