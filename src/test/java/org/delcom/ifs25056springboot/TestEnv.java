package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25056springboot.adapter.security.BcryptPasswordHasher;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.usecase.AuthUseCase;
import org.delcom.ifs25056springboot.usecase.UserUseCase;

public final class TestEnv {
    public static final String VAULT_SECRET = "test-only-vault-secret-not-production";

    final InMemoryUserRepository users = new InMemoryUserRepository();
    final AuthUseCase auth = new AuthUseCase(users, new BcryptPasswordHasher());
    final UserUseCase userUseCase = new UserUseCase(users, new BcryptPasswordHasher());
    final User user = auth.register("budi", "password123", "Budi Santoso");
}
