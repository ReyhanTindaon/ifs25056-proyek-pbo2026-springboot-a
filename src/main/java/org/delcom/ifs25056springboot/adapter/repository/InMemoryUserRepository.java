package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public class InMemoryUserRepository implements IUserRepository {
    private final InMemoryRepository<User, Integer> repository = new InMemoryRepository<>(User::getId);
    private final AtomicInteger nextId = new AtomicInteger(1);

    @Override
    public List<User> findAll() { return repository.findAll(); }

    @Override
    public Optional<User> findById(Integer id) { return repository.findById(id); }

    @Override
    public Optional<User> findByUsername(String username) {
        return repository.findBy(user -> user.getUsername().equalsIgnoreCase(username)).stream().findFirst();
    }

    @Override
    public User save(User entity) { return repository.save(entity); }

    @Override
    public User saveNew(String username, String passwordHash, String fullName, Role role) {
        return save(new User(nextId.getAndIncrement(), username, passwordHash, fullName, role, null));
    }

    @Override
    public boolean deleteById(Integer id) { return repository.deleteById(id); }

    @Override
    public void update(User entity) { repository.update(entity); }

    @Override
    public List<User> findBy(Predicate<User> predicate) { return repository.findBy(predicate); }
}
