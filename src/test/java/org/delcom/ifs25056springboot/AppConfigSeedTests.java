package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryContributionReviewRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.InMemoryVaultRepository;
import org.delcom.ifs25056springboot.adapter.ai.DemoFairnessService;
import org.delcom.ifs25056springboot.adapter.ai.OpenAiFairnessService;
import org.delcom.ifs25056springboot.config.AppConfig;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;
import org.delcom.ifs25056springboot.domain.repository.IContributionReviewRepository;
import org.delcom.ifs25056springboot.usecase.FairnessAiUseCase;
import org.delcom.ifs25056springboot.usecase.IFairnessAiService;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;

import java.time.LocalDateTime;
import java.lang.reflect.InvocationTargetException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AppConfigSeedTests {
    @Test
    void refusesToSeedWhenSampleVaultHasTooFewMembers() throws Exception {
        var seedMethod = AppConfig.class.getDeclaredMethod("seedContributions", int.class, List.class,
                IContributionRepository.class, IContributionReviewRepository.class);
        seedMethod.setAccessible(true);

        InvocationTargetException failure = assertThrows(InvocationTargetException.class,
                () -> seedMethod.invoke(null, 1, List.of(), new InMemoryContributionRepository(),
                        new InMemoryContributionReviewRepository()));

        assertInstanceOf(IllegalStateException.class, failure.getCause());
    }

    @Test
    void rootSeedDoesNotChangeOrDuplicateAnExistingNonDraftVault() throws Exception {
        TestEnv env = new TestEnv();
        var vaults = new InMemoryVaultRepository();
        var roles = new InMemoryMemberRoleRepository();
        var members = new InMemoryVaultMemberRepository();
        var messages = new InMemoryVaultMessageRepository();
        VaultUseCase vaultUseCase = new VaultUseCase(vaults, roles, members, messages, env.users);
        ApplicationRunner seed = new AppConfig().seedRootAdmin(env.auth, vaultUseCase,
                "seed-admin", "seed-admin-password");
        DefaultApplicationArguments arguments = new DefaultApplicationArguments(new String[0]);

        seed.run(arguments);

        var admin = env.users.findByUsername("seed-admin").orElseThrow();
        var sample = vaultUseCase.listVaults(admin).stream()
                .filter(vault -> vault.getName().equals("Kapsul Demo Equity & Royalty"))
                .findFirst().orElseThrow();
        messages.saveNew(new VaultMessage(0, sample.getId(), null, "Contoh", "ciphertext", LocalDateTime.now()));
        var draft = vaults.findById(sample.getId()).orElseThrow();
        draft.setReleaseCondition(ReleaseCondition.date(LocalDateTime.now().plusDays(1)));
        vaults.update(draft);
        vaultUseCase.seal(sample.getId(), admin);

        seed.run(arguments);

        assertEquals(VaultStatus.SEALED, vaultUseCase.getVault(sample.getId(), admin).getStatus());
        assertEquals(4, vaultUseCase.listRoles(sample.getId(), admin).size());
        assertEquals(4, vaultUseCase.listMembers(sample.getId(), admin).size());
    }

    @Test
    void selectsDemoOrOpenAiProviderFromCompleteConfiguration() {
        AppConfig config = new AppConfig();

        assertInstanceOf(DemoFairnessService.class, config.fairnessAiService(null, null, null));
        assertInstanceOf(DemoFairnessService.class, config.fairnessAiService(" ", " ", " "));
        assertThrows(IllegalStateException.class, () -> config.fairnessAiService("", "key", ""));
        assertThrows(IllegalStateException.class, () -> config.fairnessAiService("", "", "model"));
        assertThrows(IllegalStateException.class, () -> config.fairnessAiService(null, "key", "model"));
        assertThrows(IllegalStateException.class, () -> config.fairnessAiService("endpoint", null, "model"));
        assertThrows(IllegalStateException.class, () -> config.fairnessAiService("endpoint", "key", ""));
        IFairnessAiService provider = config.fairnessAiService(
                " https://ai.example.test/chat ", " test-key ", " test-model ");
        assertInstanceOf(OpenAiFairnessService.class, provider);
        assertThrows(IllegalStateException.class, () -> config.fairnessAiService("endpoint", "", "model"));
        assertThrows(IllegalStateException.class, () -> config.fairnessAiService("endpoint", "key", null));
        assertInstanceOf(FairnessAiUseCase.class, config.fairnessAiUseCase(new DemoFairnessService()));
    }
}
