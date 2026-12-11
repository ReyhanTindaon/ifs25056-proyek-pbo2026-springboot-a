package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultGuardianApproval;
import org.delcom.ifs25056springboot.domain.repository.IVaultGuardianApprovalRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class InMemoryVaultGuardianApprovalRepository implements IVaultGuardianApprovalRepository {
    private final ConcurrentMap<Key, VaultGuardianApproval> approvals = new ConcurrentHashMap<>();

    @Override
    public List<VaultGuardianApproval> findByVaultId(int vaultId) {
        return approvals.values().stream().filter(item -> item.vaultId() == vaultId)
                .sorted(Comparator.comparing(VaultGuardianApproval::createdAt)).toList();
    }

    @Override
    public Optional<VaultGuardianApproval> findByVaultAndMember(int vaultId, int memberId) {
        return Optional.ofNullable(approvals.get(new Key(vaultId, memberId)));
    }

    @Override
    public VaultGuardianApproval saveNew(VaultGuardianApproval approval) {
        if (approvals.putIfAbsent(new Key(approval.vaultId(), approval.memberId()), approval) != null) {
            throw new IllegalStateException("Wali sudah menyetujui kondisi rilis kapsul");
        }
        return approval;
    }

    @Override
    public void deleteByVaultId(int vaultId) {
        approvals.keySet().removeIf(key -> key.vaultId() == vaultId);
    }

    private record Key(int vaultId, int memberId) {
    }
}
