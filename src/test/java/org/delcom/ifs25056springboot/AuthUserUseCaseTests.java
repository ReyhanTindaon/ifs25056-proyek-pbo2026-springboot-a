package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthUserUseCaseTests {
    private TestEnv env;

    @BeforeEach
    void setUp() {
        env = new TestEnv();
    }

    @Test
    void registerValidation() {
        assertThrows(ValidationException.class, () -> env.auth.register("", "password123", "Nama"));
        assertThrows(ValidationException.class, () -> env.auth.register(null, "password123", "Nama"));
        assertThrows(ValidationException.class, () -> env.auth.register("u1", "short", "Nama"));
        assertThrows(ValidationException.class, () -> env.auth.register("u1", null, "Nama"));
        assertThrows(ValidationException.class, () -> env.auth.register("u1", "password123", null));
        assertThrows(ValidationException.class, () -> env.auth.register("u1", "password123", " "));
        assertThrows(ValidationException.class, () -> env.auth.register("BUDI", "password123", "Lain"));
    }

    @Test
    void registerCreatesUserWithHashedPassword() {
        User user = env.auth.register(" sari ", "password123", " Sari Dewi ");
        assertEquals("sari", user.getUsername());
        assertEquals("Sari Dewi", user.getFullName());
        assertEquals(Role.USER, user.getRole());
        assertFalse(user.getPasswordHash().contains("password123"));
        assertFalse(user.isAdmin());
    }

    @Test
    void loginSucceedsAndFailsGenerically() {
        assertEquals(env.user.getId(), env.auth.login("budi", "password123").getId());
        String[][] bad = {{"budi", "salah"}, {"tidakada", "password123"}};
        String message = null;
        for (String[] pair : bad) {
            ValidationException ex = assertThrows(ValidationException.class, () -> env.auth.login(pair[0], pair[1]));
            if (message == null) {
                message = ex.getMessage();
            }
            assertEquals(message, ex.getMessage()); // tidak membocorkan field mana yang salah
        }
        assertThrows(ValidationException.class, () -> env.auth.login("", "x"));
        assertThrows(ValidationException.class, () -> env.auth.login("budi", ""));
        assertThrows(ValidationException.class, () -> env.auth.login("budi", null));
        assertThrows(ValidationException.class, () -> env.auth.login(null, null));
    }

    @Test
    void rootAdminIsCreatedAndSyncedWithConfig() {
        User first = env.auth.ensureRootAdmin("admin", "admin");
        assertTrue(first.isAdmin());
        assertEquals(first.getId(), env.auth.login("admin", "admin").getId());
        // dijalankan lagi dengan konfigurasi sama: tidak berubah
        assertEquals(first.getId(), env.auth.ensureRootAdmin("admin", "admin").getId());
        // password di konfigurasi berubah: hash ikut diperbarui
        User again = env.auth.ensureRootAdmin("admin", "passwordbaru");
        assertEquals(first.getId(), again.getId());
        assertEquals(first.getId(), env.auth.login("admin", "passwordbaru").getId());
        assertThrows(ValidationException.class, () -> env.auth.login("admin", "admin"));
        assertThrows(ValidationException.class, () -> env.auth.ensureRootAdmin("", "x"));
        assertThrows(ValidationException.class, () -> env.auth.ensureRootAdmin(null, "x"));
        assertThrows(ValidationException.class, () -> env.auth.ensureRootAdmin("admin", null));
        assertThrows(ValidationException.class, () -> env.auth.ensureRootAdmin("admin", " "));
    }

    @Test
    void rootAdminPromotesExistingRegularUser() {
        env.auth.register("admin", "password123", "Admin Biasa");
        User root = env.auth.ensureRootAdmin("admin", "password123");
        assertTrue(root.isAdmin());
        assertTrue(env.auth.login("admin", "password123").isAdmin());
    }

    @Test
    void updateProfile() {
        int id = env.user.getId();
        env.userUseCase.updateProfile(id, " Budi Baru ", "passwordbaru1", "foto.png");
        User user = env.userUseCase.getUser(id);
        assertEquals("Budi Baru", user.getFullName());
        assertEquals("foto.png", user.getPhotoPath());
        assertEquals(id, env.auth.login("budi", "passwordbaru1").getId());
        String hash = user.getPasswordHash();
        env.userUseCase.updateProfile(id, "Budi Baru", null, null);
        env.userUseCase.updateProfile(id, "Budi Baru", "", null);
        assertEquals(hash, env.userUseCase.getUser(id).getPasswordHash());
        assertEquals("foto.png", env.userUseCase.getUser(id).getPhotoPath());
        assertNotEquals(0, env.userUseCase.listUsers().size());
    }

    @Test
    void updateProfileValidation() {
        int id = env.user.getId();
        assertThrows(ValidationException.class, () -> env.userUseCase.updateProfile(id, " ", null, null));
        assertThrows(ValidationException.class, () -> env.userUseCase.updateProfile(id, null, null, null));
        assertThrows(ValidationException.class, () -> env.userUseCase.updateProfile(id, "Budi", "pendek", null));
        assertThrows(EntityNotFoundException.class, () -> env.userUseCase.updateProfile(9999, "Budi", null, null));
    }

    @Test
    void resetPasswordRequiresMatchingUsernameAndFullName() {
        env.auth.register("siti", "password123", "Siti Aminah");
        env.auth.resetPassword(" siti ", "siti aminah", "passwordbaru1");
        assertEquals("siti", env.auth.login("siti", "passwordbaru1").getUsername());
        assertThrows(ValidationException.class, () -> env.auth.login("siti", "password123"));
    }

    @Test
    void resetPasswordRejectsInvalidInput() {
        env.auth.register("rina", "password123", "Rina Wati");
        assertThrows(ValidationException.class, () -> env.auth.resetPassword("", "Rina Wati", "passwordbaru1"));
        assertThrows(ValidationException.class, () -> env.auth.resetPassword(null, "Rina Wati", "passwordbaru1"));
        assertThrows(ValidationException.class, () -> env.auth.resetPassword("rina", "  ", "passwordbaru1"));
        assertThrows(ValidationException.class, () -> env.auth.resetPassword("rina", null, "passwordbaru1"));
        assertThrows(ValidationException.class, () -> env.auth.resetPassword("rina", "Rina Wati", "pendek"));
        assertThrows(ValidationException.class, () -> env.auth.resetPassword("rina", "Rina Wati", null));
        assertThrows(ValidationException.class, () -> env.auth.resetPassword("rina", "Orang Lain", "passwordbaru1"));
        assertThrows(ValidationException.class, () -> env.auth.resetPassword("tidakada", "Rina Wati", "passwordbaru1"));
        assertEquals("rina", env.auth.login("rina", "password123").getUsername());
    }
}
