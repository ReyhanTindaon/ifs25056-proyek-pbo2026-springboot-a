package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public class InMemoryContributionRepository implements IContributionRepository {
    private final InMemoryRepository<Contribution, Integer> repository =
            new InMemoryRepository<>(Contribution::getId);
    private final AtomicInteger nextId = new AtomicInteger(1);

    @Override public List<Contribution> findAll() { return repository.findAll(); }
    @Override public Optional<Contribution> findById(Integer id) { return repository.findById(id); }
    @Override public Contribution save(Contribution contribution) { return repository.save(contribution); }
    @Override public boolean deleteById(Integer id) { return repository.deleteById(id); }
    @Override public void update(Contribution contribution) { repository.update(contribution); }
    @Override public List<Contribution> findBy(Predicate<Contribution> predicate) {
        return repository.findBy(predicate);
    }
    @Override public List<Contribution> findByVaultId(int vaultId) {
        return repository.findBy(contribution -> contribution.getVaultId() == vaultId);
    }
    @Override public Contribution saveNew(Contribution contribution) {
        return save(new Contribution(nextId.getAndIncrement(), contribution.getVaultId(), contribution.getMemberId(),
                contribution.getType(), contribution.getDate(), contribution.getHours(), contribution.getAmount(),
                contribution.getDescription(), contribution.getEvidencePath(), contribution.getStatus(),
                contribution.getCreatedAt()));
    }
}
