package org.delcom.ifs25056springboot.domain.repository;

public interface IVaultCipher {
    String encrypt(String plaintext);

    String decrypt(String encryptedText);
}
