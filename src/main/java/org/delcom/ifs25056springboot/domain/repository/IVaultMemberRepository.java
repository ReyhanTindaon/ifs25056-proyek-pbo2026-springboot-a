package org.delcom.ifs25056springboot.domain.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultMember;

import java.util.List;

public interface IVaultMemberRepository extends IRepository<VaultMember, Integer> {
    List<VaultMember> findByVaultId(int vaultId);

    List<VaultMember> findByRoleId(int roleId);

    VaultMember saveNew(VaultMember member);

    void deleteByVaultId(int vaultId);

    void deleteByRoleId(int roleId);

    boolean markLeft(int memberId);
}
