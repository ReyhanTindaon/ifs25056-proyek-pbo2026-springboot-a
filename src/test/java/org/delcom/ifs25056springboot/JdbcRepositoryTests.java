package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.SchemaInitializer;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Menguji repository pengguna pada H2 dalam mode PostgreSQL. */
class JdbcRepositoryTests {
    private JdbcUserRepository users;
    private int userId;

    @BeforeEach
    void setUp() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        DataSource source = dataSource;
        SchemaInitializer.initialize(source);
        SchemaInitializer.initialize(source);
        users = new JdbcUserRepository(source);
        userId = users.saveNew("budi", "hash", "Budi", Role.USER).getId();
    }

    @Test
    void userRepositoryCrud() {
        User found = users.findByUsername("BUDI").orElseThrow();
        assertEquals(userId, found.getId());
        assertEquals(Role.USER, found.getRole());
        assertTrue(users.findByUsername("tidakada").isEmpty());
        assertTrue(users.findById(999).isEmpty());

        found.changeFullName("Budi Baru");
        found.changePhotoPath("f.png");
        found.changePasswordHash("hash2");
        users.update(found);
        User reloaded = users.findById(userId).orElseThrow();
        assertEquals("Budi Baru", reloaded.getFullName());
        assertEquals("f.png", reloaded.getPhotoPath());
        assertEquals("hash2", reloaded.getPasswordHash());
        assertEquals(1, users.findAll().size());
        assertEquals(1, users.findBy(u -> u.getUsername().equals("budi")).size());
        assertThrows(IllegalStateException.class, () -> users.saveNew("budi", "h", "Dobel", Role.USER));

        User copy = users.save(new User(0, "sari", "h", "Sari", Role.ADMIN, null));
        assertTrue(copy.isAdmin());
        assertTrue(users.deleteById(copy.getId()));
        assertFalse(users.deleteById(copy.getId()));
    }
}
