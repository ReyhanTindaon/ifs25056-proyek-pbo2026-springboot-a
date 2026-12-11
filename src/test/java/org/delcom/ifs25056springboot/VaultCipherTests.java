package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.security.VaultCipher;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.Provider;
import java.security.Security;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VaultCipherTests {
    @Test
    void encryptsAndDecryptsUtf8Messages() {
        VaultCipher cipher = new VaultCipher(TestEnv.VAULT_SECRET);
        String plaintext = "Pesan privat untuk ahli waris 🔐";

        assertEquals(plaintext, cipher.decrypt(cipher.encrypt(plaintext)));
    }

    @Test
    void generatesDifferentIvForEachEncryption() {
        VaultCipher cipher = new VaultCipher(TestEnv.VAULT_SECRET);
        byte[] first = Base64.getDecoder().decode(cipher.encrypt("same message"));
        byte[] second = Base64.getDecoder().decode(cipher.encrypt("same message"));

        assertNotEquals(new String(first, 0, 12, StandardCharsets.ISO_8859_1),
                new String(second, 0, 12, StandardCharsets.ISO_8859_1));
    }

    @Test
    void rejectsTamperedMalformedAndTooShortPayloadsWithSafeMessage() {
        VaultCipher cipher = new VaultCipher(TestEnv.VAULT_SECRET);
        byte[] payload = Base64.getDecoder().decode(cipher.encrypt("authenticated"));
        payload[12] ^= 1;
        DomainException tampered = assertThrows(DomainException.class,
                () -> cipher.decrypt(Base64.getEncoder().encodeToString(payload)));
        assertEquals("Pesan terenkripsi rusak atau telah diubah", tampered.getMessage());
        assertThrows(DomainException.class, () -> cipher.decrypt("not-base64"));
        assertThrows(DomainException.class,
                () -> cipher.decrypt(Base64.getEncoder().encodeToString(new byte[11])));
        assertThrows(DomainException.class, () -> new VaultCipher("another-test-secret-123").decrypt(
                new VaultCipher(TestEnv.VAULT_SECRET).encrypt("secret")));
    }

    @Test
    void rejectsMissingOrShortSecretAndAcceptsMinimumLength() {
        IllegalArgumentException missing = assertThrows(IllegalArgumentException.class,
                () -> new VaultCipher(null));
        assertTrue(missing.getMessage().contains("VAULT_SECRET"));
        assertThrows(IllegalArgumentException.class, () -> new VaultCipher(""));
        assertThrows(IllegalArgumentException.class, () -> new VaultCipher("123456789012345"));
        assertEquals("ok", new VaultCipher("1234567890123456").decrypt(
                new VaultCipher("1234567890123456").encrypt("ok")));
    }

    @Test
    void hidesCryptographicProviderFailures() {
        VaultCipher cipher = new VaultCipher(TestEnv.VAULT_SECRET);
        String encrypted = cipher.encrypt("provider failure");

        withoutSunJce(() -> assertThrows(IllegalStateException.class,
                () -> new VaultCipher(TestEnv.VAULT_SECRET)));
        withoutSunJce(() -> assertThrows(DomainException.class, () -> cipher.encrypt("provider failure")));
        withoutSunJce(() -> assertThrows(DomainException.class, () -> cipher.decrypt(encrypted)));
    }

    private static void withoutSunJce(Runnable action) {
        Provider provider = Security.getProvider("SunJCE");
        if (provider == null) {
            throw new AssertionError("SunJCE provider is unavailable");
        }
        Security.removeProvider(provider.getName());
        try {
            action.run();
        } finally {
            Security.insertProviderAt(provider, 1);
        }
    }
}
