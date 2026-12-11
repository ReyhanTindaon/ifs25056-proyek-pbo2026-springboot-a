package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.repository.IMemberRoleRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public class InMemoryMemberRoleRepository implements IMemberRoleRepository {
    private final InMemoryRepository<MemberRole, Integer> repository = new InMemoryRepository<>(MemberRole::getId);
    private final AtomicInteger nextId = new AtomicInteger(1);

    @Override public List<MemberRole> findAll() { return repository.findAll(); }
    @Override public Optional<MemberRole> findById(Integer id) { return repository.findById(id); }
    @Override public MemberRole save(MemberRole role) { return repository.save(role); }
    @Override public boolean deleteById(Integer id) { return repository.deleteById(id); }
    @Override public void update(MemberRole role) { repository.update(role); }
    @Override public List<MemberRole> findBy(Predicate<MemberRole> predicate) { return repository.findBy(predicate); }
    @Override public List<MemberRole> findByVaultId(int vaultId) {
        return repository.findBy(role -> role.getVaultId() == vaultId);
    }

    @Override
    public MemberRole saveNew(MemberRole role) {
        return save(new MemberRole(nextId.getAndIncrement(), role.getVaultId(), role.getName(), role.getHourlyRate()));
    }
}
