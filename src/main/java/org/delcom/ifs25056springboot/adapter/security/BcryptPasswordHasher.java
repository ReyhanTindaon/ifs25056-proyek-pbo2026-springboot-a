package org.delcom.ifs25056springboot.adapter.security;

import org.delcom.ifs25056springboot.domain.repository.IPasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Hash password dengan BCrypt (salt acak otomatis, adaptive cost). Bukan SHA-256/MD5. */
public class BcryptPasswordHasher implements IPasswordHasher {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String passwordHash) {
        if (rawPassword == null || passwordHash == null) {
            return false;
        }
        return encoder.matches(rawPassword, passwordHash);
    }
}
