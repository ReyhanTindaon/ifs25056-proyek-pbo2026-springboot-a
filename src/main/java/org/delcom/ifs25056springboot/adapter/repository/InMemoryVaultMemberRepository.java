package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.repository.IVaultMemberRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public class InMemoryVaultMemberRepository implements IVaultMemberRepository {
    private final InMemoryRepository<VaultMember, Integer> repository = new InMemoryRepository<>(VaultMember::getId);
    private final AtomicInteger nextId = new AtomicInteger(1);

    @Override public List<VaultMember> findAll() { return repository.findAll(); }
    @Override public Optional<VaultMember> findById(Integer id) { return repository.findById(id); }
    @Override public VaultMember save(VaultMember member) { return repository.save(member); }
    @Override public boolean deleteById(Integer id) { return repository.deleteById(id); }
    @Override public void update(VaultMember member) { repository.update(member); }
    @Override public List<VaultMember> findBy(Predicate<VaultMember> predicate) { return repository.findBy(predicate); }
    @Override public List<VaultMember> findByVaultId(int vaultId) {
        return repository.findBy(member -> member.getVaultId() == vaultId);
    }
    @Override public List<VaultMember> findByRoleId(int roleId) {
        return repository.findBy(member -> member.getRoleId() == roleId);
    }
    @Override public VaultMember saveNew(VaultMember member) {
        return save(new VaultMember(nextId.getAndIncrement(), member.getVaultId(), member.getName(),
                member.getEmail(), member.getRoleId(), member.getStatus()));
    }
    @Override public void deleteByVaultId(int vaultId) {
        findByVaultId(vaultId).forEach(member -> deleteById(member.getId()));
    }
    @Override public void deleteByRoleId(int roleId) {
        findByRoleId(roleId).forEach(member -> deleteById(member.getId()));
    }

    @Override
    public synchronized boolean markLeft(int memberId) {
        VaultMember member = findById(memberId).orElse(null);
        if (member == null || member.getStatus() != VaultMemberStatus.ACTIVE) {
            return false;
        }
        member.markLeft();
        update(member);
        return true;
    }
}
