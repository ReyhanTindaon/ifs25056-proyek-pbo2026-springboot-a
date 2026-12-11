package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.repository.IVaultMessageRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public class InMemoryVaultMessageRepository implements IVaultMessageRepository {
    private final InMemoryRepository<VaultMessage, Integer> repository =
            new InMemoryRepository<>(VaultMessage::getId);
    private final AtomicInteger nextId = new AtomicInteger(1);

    @Override public List<VaultMessage> findAll() { return repository.findAll(); }
    @Override public Optional<VaultMessage> findById(Integer id) { return repository.findById(id); }
    @Override public VaultMessage save(VaultMessage message) { return repository.save(message); }
    @Override public void update(VaultMessage message) { repository.update(message); }
    @Override public boolean deleteById(Integer id) { return repository.deleteById(id); }
    @Override public List<VaultMessage> findBy(Predicate<VaultMessage> predicate) {
        return repository.findBy(predicate);
    }
    @Override public List<VaultMessage> findByVaultId(int vaultId) {
        return repository.findBy(message -> message.getVaultId() == vaultId);
    }

    @Override
    public VaultMessage saveNew(VaultMessage source) {
        return save(new VaultMessage(nextId.getAndIncrement(), source.getVaultId(), source.getRecipientMemberId(),
                source.getTitle(), source.getEncryptedBody(), source.getCreatedAt()));
    }
}
