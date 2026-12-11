package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.repository.IVaultShareSnapshotRepository;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class InMemoryVaultShareSnapshotRepository implements IVaultShareSnapshotRepository {
    private final ConcurrentMap<Key, VaultShareSnapshot> snapshots = new ConcurrentHashMap<>();

    @Override
    public List<VaultShareSnapshot> findByVaultId(int vaultId) {
        return snapshots.values().stream().filter(item -> item.vaultId() == vaultId)
                .sorted(Comparator.comparingInt(VaultShareSnapshot::memberId)).toList();
    }

    @Override
    public synchronized void replaceForVault(int vaultId, List<VaultShareSnapshot> replacements) {
        if (replacements.stream().anyMatch(item -> item.vaultId() != vaultId)) {
            throw new IllegalArgumentException("Snapshot harus merujuk ke kapsul yang sama");
        }
        snapshots.keySet().removeIf(key -> key.vaultId() == vaultId);
        for (VaultShareSnapshot snapshot : replacements) {
            snapshots.put(new Key(snapshot.vaultId(), snapshot.memberId()), snapshot);
        }
    }

    @Override
    public void deleteByVaultId(int vaultId) {
        snapshots.keySet().removeIf(key -> key.vaultId() == vaultId);
    }

    private record Key(int vaultId, int memberId) {
    }
}
