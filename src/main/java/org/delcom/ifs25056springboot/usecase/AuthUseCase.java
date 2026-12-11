package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IPasswordHasher;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;

/** Registrasi, login, dan pembuatan admin awal. */
public class AuthUseCase {
    public static final int MIN_PASSWORD_LENGTH = 8;

    private final IUserRepository userRepository;
    private final IPasswordHasher passwordHasher;

    public AuthUseCase(IUserRepository userRepository, IPasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    public User register(String username, String password, String fullName) {
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username tidak boleh kosong");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Password minimal " + MIN_PASSWORD_LENGTH + " karakter");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new ValidationException("Nama lengkap tidak boleh kosong");
        }
        String normalized = username.strip();
        if (userRepository.findByUsername(normalized).isPresent()) {
            throw new ValidationException("Username sudah digunakan");
        }
        return userRepository.saveNew(normalized, passwordHasher.hash(password), fullName.strip(), Role.USER);
    }

    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ValidationException("Username dan password wajib diisi");
        }
        return userRepository.findByUsername(username.strip())
                .filter(user -> passwordHasher.matches(password, user.getPasswordHash()))
                .orElseThrow(() -> new ValidationException("Username atau password salah"));
    }

    /**
     * Lupa password: username dan nama lengkap harus cocok dengan data akun, lalu password diganti.
     * Pesan galat sengaja sama untuk semua kegagalan pencocokan agar username tidak bisa ditebak.
     */
    public User resetPassword(String username, String fullName, String newPassword) {
        if (username == null || username.isBlank() || fullName == null || fullName.isBlank()) {
            throw new ValidationException("Username dan nama lengkap wajib diisi");
        }
        if (newPassword == null || newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Password minimal " + MIN_PASSWORD_LENGTH + " karakter");
        }
        User user = userRepository.findByUsername(username.strip())
                .filter(found -> found.getFullName().equalsIgnoreCase(fullName.strip()))
                .orElseThrow(() -> new ValidationException("Username atau nama lengkap tidak cocok"));
        user.changePasswordHash(passwordHasher.hash(newPassword));
        userRepository.update(user);
        return user;
    }

    /** Menjamin akun root dari ROOT_USERNAME/ROOT_PASSWORD ada, berperan ADMIN, dan passwordnya sesuai konfigurasi. */
    public User ensureRootAdmin(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new ValidationException("ROOT_USERNAME dan ROOT_PASSWORD wajib diisi");
        }
        User root = userRepository.findByUsername(username.strip()).orElse(null);
        if (root == null) {
            return userRepository.saveNew(username.strip(), passwordHasher.hash(password),
                    "Administrator", Role.ADMIN);
        }
        boolean changed = false;
        if (!passwordHasher.matches(password, root.getPasswordHash())) {
            root.changePasswordHash(passwordHasher.hash(password));
            changed = true;
        }
        if (!root.isAdmin()) {
            root.changeRole(Role.ADMIN);
            changed = true;
        }
        if (changed) {
            userRepository.update(root);
        }
        return root;
    }
}
