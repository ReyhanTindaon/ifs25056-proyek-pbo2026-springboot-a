package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.exception.EntityNotFoundException;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IPasswordHasher;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;

import java.util.List;

/** Manajemen profil pengguna. */
public class UserUseCase {
    private final IUserRepository userRepository;
    private final IPasswordHasher passwordHasher;

    public UserUseCase(IUserRepository userRepository, IPasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    public List<User> listUsers() {
        return userRepository.findAll();
    }

    public User getUser(int userId) {
        return userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException(userId, "Pengguna"));
    }

    /** {@code newPassword} dan {@code photoPath} bernilai null/kosong bila tidak diubah. */
    public User updateProfile(int userId, String fullName, String newPassword, String photoPath) {
        User user = getUser(userId);
        if (fullName == null || fullName.isBlank()) {
            throw new ValidationException("Nama lengkap tidak boleh kosong");
        }
        if (newPassword != null && !newPassword.isEmpty()
                && newPassword.length() < AuthUseCase.MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Password minimal " + AuthUseCase.MIN_PASSWORD_LENGTH + " karakter");
        }
        user.changeFullName(fullName.strip());
        if (newPassword != null && !newPassword.isEmpty()) {
            user.changePasswordHash(passwordHasher.hash(newPassword));
        }
        if (photoPath != null) {
            user.changePhotoPath(photoPath);
        }
        userRepository.update(user);
        return user;
    }
}
