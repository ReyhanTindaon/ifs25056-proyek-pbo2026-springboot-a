package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.repository.IVaultRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public class InMemoryVaultRepository implements IVaultRepository {
    private final InMemoryRepository<Vault, Integer> repository = new InMemoryRepository<>(Vault::getId);
    private final AtomicInteger nextId = new AtomicInteger(1);

    @Override public List<Vault> findAll() { return repository.findAll(); }
    @Override public Optional<Vault> findById(Integer id) { return repository.findById(id); }
    @Override public Vault save(Vault vault) { return repository.save(vault); }
    @Override public boolean deleteById(Integer id) { return repository.deleteById(id); }
    @Override public void update(Vault vault) { repository.update(vault); }
    @Override public List<Vault> findBy(Predicate<Vault> predicate) { return repository.findBy(predicate); }

    @Override
    public List<Vault> findByUserId(int userId) {
        return repository.findBy(vault -> vault.getUserId() == userId);
    }

    @Override
    public Vault saveNew(Vault source) {
        return save(new Vault(nextId.getAndIncrement(), source.getUserId(), source.getName(), source.getDescription(),
                source.getStatus(), source.getRoyaltyPoolPercent(), source.getRoyaltyRevenue(),
                source.getRequiredApprovals(), source.getCreatedAt(), source.getRiskWeights()));
    }

    public Vault saveNew(int userId, String name, String description) {
        return saveNew(new Vault(0, userId, name, description, VaultStatus.DRAFT, BigDecimal.ZERO, BigDecimal.ZERO,
                1, LocalDateTime.now(), new RiskWeights()));
    }
}
