package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.usecase.AuthUseCase;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.repository.IVaultRepository;
import org.delcom.ifs25056springboot.domain.repository.IMemberRoleRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultMemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = "app.vault-secret=" + TestEnv.VAULT_SECRET)
class KapsulKunciApplicationTests {
    @Autowired
    private AuthUseCase authUseCase;
    @Autowired
    private IVaultRepository vaultRepository;
    @Autowired
    private IMemberRoleRepository roleRepository;
    @Autowired
    private IVaultMemberRepository memberRepository;

    @Test
    void contextLoadsWithRootAdmin() {
        User admin = authUseCase.login("admin", "admin12345");
        assertTrue(admin.isAdmin());
        var sample = vaultRepository.findByUserId(admin.getId()).stream()
                .filter(vault -> vault.getName().equals("Kapsul Demo Equity & Royalty")).findFirst().orElseThrow();
        assertEquals(4, roleRepository.findByVaultId(sample.getId()).size());
        assertEquals(4, memberRepository.findByVaultId(sample.getId()).size());
    }
}
