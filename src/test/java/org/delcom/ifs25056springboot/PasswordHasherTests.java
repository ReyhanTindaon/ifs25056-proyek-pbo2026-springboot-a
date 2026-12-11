package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.security.BcryptPasswordHasher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTests {
    private final BcryptPasswordHasher hasher = new BcryptPasswordHasher();

    @Test
    void bcryptIsSaltedAndVerifiable() {
        String first = hasher.hash("rahasia123");
        String second = hasher.hash("rahasia123");
        assertNotEquals(first, second);
        assertTrue(first.startsWith("$2"));
        assertTrue(hasher.matches("rahasia123", first));
        assertFalse(hasher.matches("salah", first));
    }

    @Test
    void rejectsInvalidInput() {
        assertFalse(hasher.matches("x", "bukan-hash"));
        assertFalse(hasher.matches("x", "pbkdf2$abc$zz$yy"));
        assertFalse(hasher.matches(null, hasher.hash("abc12345")));
        assertFalse(hasher.matches("x", null));
    }
}
