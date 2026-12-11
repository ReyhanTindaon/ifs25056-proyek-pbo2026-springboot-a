package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryTests {
    @Test
    void genericInMemoryRepository() {
        InMemoryRepository<User, Integer> repo = new InMemoryRepository<>(User::getId);
        User user = new User(1, "a", "h", "A", Role.USER, null);
        repo.save(user);
        assertThrows(IllegalStateException.class, () -> repo.save(user));
        assertEquals(1, repo.findAll().size());
        assertTrue(repo.findById(1).isPresent());
        assertTrue(repo.findById(2).isEmpty());
        assertEquals(1, repo.findBy(u -> u.getUsername().equals("a")).size());
        repo.update(user);
        assertThrows(IllegalStateException.class, () -> repo.update(new User(9, "z", "h", "Z", Role.USER, null)));
        assertTrue(repo.deleteById(1));
        assertFalse(repo.deleteById(1));
    }

    @Test
    void inMemoryUserRepository() {
        InMemoryUserRepository repo = new InMemoryUserRepository();
        User saved = repo.saveNew("Budi", "h", "Budi", Role.USER);
        assertEquals(saved.getId(), repo.findByUsername("budi").orElseThrow().getId());
        assertTrue(repo.findByUsername("x").isEmpty());
        assertEquals(1, repo.findBy(u -> true).size());
        assertEquals(1, repo.findAll().size());
        repo.update(saved);
        assertTrue(repo.findById(saved.getId()).isPresent());
        assertEquals(2, repo.saveNew("sari", "h", "Sari", Role.ADMIN).getId());
        assertTrue(repo.deleteById(2));
    }
}
