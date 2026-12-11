package org.delcom.ifs25056springboot.adapter.security;

import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.domain.repository.IVaultCipher;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

public final class VaultCipher implements IVaultCipher {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final String KEY_DERIVATION = "PBKDF2WithHmacSHA256";
    private static final byte[] APPLICATION_SALT =
            "KapsulKunci:vault-message-encryption:v1".getBytes(StandardCharsets.UTF_8);
    private static final int ITERATIONS = 210_000;
    private static final int KEY_BITS = 256;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int MIN_PAYLOAD_BYTES = IV_BYTES + TAG_BITS / Byte.SIZE;

    private final SecretKeySpec key;
    private final SecureRandom random;

    public VaultCipher(String secret) {
        this(secret, new SecureRandom());
    }

    VaultCipher(String secret, SecureRandom random) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalArgumentException("VAULT_SECRET wajib diisi dan minimal 16 karakter");
        }
        this.random = random;
        PBEKeySpec keySpec = new PBEKeySpec(secret.toCharArray(), APPLICATION_SALT, ITERATIONS, KEY_BITS);
        try {
            byte[] keyBytes = SecretKeyFactory.getInstance(KEY_DERIVATION).generateSecret(keySpec).getEncoded();
            key = new SecretKeySpec(keyBytes, "AES");
            Arrays.fill(keyBytes, (byte) 0);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Tidak dapat menyiapkan enkripsi brankas", exception);
        } finally {
            keySpec.clearPassword();
        }
    }

    @Override
    public String encrypt(String plaintext) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + ciphertext.length)
                    .put(iv).put(ciphertext).array());
        } catch (GeneralSecurityException exception) {
            throw new DomainException("Pesan gagal dienkripsi");
        }
    }

    @Override
    public String decrypt(String encryptedText) {
        try {
            byte[] payload = Base64.getDecoder().decode(encryptedText);
            if (payload.length < MIN_PAYLOAD_BYTES) {
                throw new IllegalArgumentException("Payload terlalu pendek");
            }
            ByteBuffer buffer = ByteBuffer.wrap(payload);
            byte[] iv = new byte[IV_BYTES];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new DomainException("Pesan terenkripsi rusak atau telah diubah");
        }
    }
}
