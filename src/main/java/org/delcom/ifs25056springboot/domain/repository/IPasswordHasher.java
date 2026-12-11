package org.delcom.ifs25056springboot.domain.repository;

/** Port hashing password. Implementasi (BCrypt) ada di adapter agar domain bebas dari library framework. */
public interface IPasswordHasher {
    String hash(String rawPassword);

    boolean matches(String rawPassword, String passwordHash);
}
