package org.delcom.ifs25056springboot;

import com.vaadin.flow.server.AppShellSettings;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.ValidationException;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultMessageRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.VaultMessageUseCase;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

class KapsulKunciApplicationBootTests {
    private static final String[] WEB_ON_RANDOM_PORT = {
            "--server.port=0", "--app.vault-secret=" + TestEnv.VAULT_SECRET
    };
    private static final String[] MAIN_ARGS = {"--spring.main.web-application-type=none"};

    @Test
    void startReadsEnvFileAndBootsContext() throws Exception {
        Path env = Files.createTempFile("kapsulkunci", ".env");
        Files.writeString(env, "CM_BOOT=ya\nVAULT_SECRET=" + TestEnv.VAULT_SECRET + "\n");
        try (ConfigurableApplicationContext context = KapsulKunciApplication.start(env, WEB_ON_RANDOM_PORT)) {
            assertTrue(context.isActive());
            assertDemoSeed(context);
        }
    }

    private static void assertDemoSeed(ConfigurableApplicationContext context) throws Exception {
        User admin = context.getBean(IUserRepository.class).findByUsername("admin").orElseThrow();
        VaultUseCase vaultUseCase = context.getBean(VaultUseCase.class);
        Vault demo = findVault(vaultUseCase.listVaults(admin), "Kapsul Demo Equity & Royalty");
        List<VaultMember> demoMembers = vaultUseCase.listMembers(demo.getId(), admin);
        List<MemberRole> demoRoles = vaultUseCase.listRoles(demo.getId(), admin);
        assertEquals(VaultStatus.DRAFT, demo.getStatus());
        assertEquals(4, demoMembers.size());
        assertEquals(4, demoRoles.size());
        assertEquals(4, demoMembers.stream().map(VaultMember::getRoleId).distinct().count());

        List<Contribution> demoContributions = context.getBean(IContributionRepository.class)
                .findByVaultId(demo.getId());
        assertTrue(demoContributions.size() >= 13);
        assertTrue(demoContributions.stream().anyMatch(item -> item.getStatus() == ContributionStatus.VERIFIED));
        assertTrue(demoContributions.stream().anyMatch(item -> item.getStatus() == ContributionStatus.PENDING));
        assertTrue(demoContributions.stream().anyMatch(item -> item.getStatus() == ContributionStatus.REJECTED));
        var findings = context.getBean(FairnessAnalyzer.class).analyze(demoContributions, demoMembers, demoRoles)
                .findings();
        assertTrue(findings.stream().anyMatch(finding -> finding.ruleCode().equals("MEMBER_HOURS_LIMIT")));
        assertTrue(findings.stream().anyMatch(finding -> finding.ruleCode().equals("IMPLICIT_RATE_OUTLIER")));

        IVaultMessageRepository messageRepository = context.getBean(IVaultMessageRepository.class);
        List<VaultMessage> demoMessages = messageRepository.findByVaultId(demo.getId());
        assertEquals(2, demoMessages.size());
        assertFalse(demoMessages.getFirst().getEncryptedBody().contains("hanya dapat dibuka"));
        VaultMessageUseCase messageUseCase = context.getBean(VaultMessageUseCase.class);
        assertThrows(ValidationException.class,
                () -> messageUseCase.readBody(demo.getId(), demoMessages.getFirst().getId(), admin));

        Vault released = findVault(vaultUseCase.listVaults(admin), "Kapsul Demo Dirilis");
        assertEquals(VaultStatus.RELEASED, released.getStatus());
        List<VaultShareSnapshot> snapshots = context.getBean(IVaultShareSnapshotRepository.class)
                .findByVaultId(released.getId());
        assertEquals(4, snapshots.size());
        assertEquals(new BigDecimal("100.00"), snapshots.stream().map(VaultShareSnapshot::percent)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        List<VaultMessage> releasedMessages = messageRepository.findByVaultId(released.getId());
        assertEquals(1, releasedMessages.size());
        assertEquals("Pesan ini dapat dibuka karena kapsul contoh sudah dirilis.",
                messageUseCase.readBody(released.getId(), releasedMessages.getFirst().getId(), admin));

        MemberRole developer = demoRoles.stream().filter(role -> role.getName().equals("Pengembang"))
                .findFirst().orElseThrow();
        MemberRole analyst = demoRoles.stream().filter(role -> role.getName().equals("Analis"))
                .findFirst().orElseThrow();
        VaultMember danu = demoMembers.stream().filter(member -> member.getName().equals("Danu"))
                .findFirst().orElseThrow();
        vaultUseCase.updateMember(demo.getId(), danu.getId(), admin, danu.getName(), danu.getEmail(),
                developer.getId());
        DefaultApplicationArguments arguments = new DefaultApplicationArguments(new String[0]);
        context.getBean("seedRootAdmin", ApplicationRunner.class).run(arguments);
        assertEquals(analyst.getId(), vaultUseCase.getMember(demo.getId(), danu.getId(), admin).getRoleId());

        int contributionCount = demoContributions.size();
        int releasedMessageCount = releasedMessages.size();
        for (String runner : List.of("seedRootAdmin", "seedExampleContributions",
                "seedDemoMessages", "seedReleasedDemoVault")) {
            context.getBean(runner, ApplicationRunner.class).run(arguments);
        }
        assertEquals(contributionCount, context.getBean(IContributionRepository.class)
                .findByVaultId(demo.getId()).size());
        assertEquals(2, messageRepository.findByVaultId(demo.getId()).size());
        assertEquals(releasedMessageCount, messageRepository.findByVaultId(released.getId()).size());
        assertEquals(VaultStatus.DRAFT, vaultUseCase.getVault(demo.getId(), admin).getStatus());
        assertEquals(VaultStatus.RELEASED, vaultUseCase.getVault(released.getId(), admin).getStatus());
    }

    private static Vault findVault(List<Vault> vaults, String name) {
        return vaults.stream().filter(vault -> vault.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void startFailsWhenEnvFileCannotBeRead() throws IOException {
        Path env = Files.createTempFile("kapsulkunci", ".env");
        Files.write(env, new byte[] {(byte) 0xff, (byte) 0xfe, (byte) 0xfd}); // bukan UTF-8 yang valid
        assertThrows(IllegalStateException.class, () -> KapsulKunciApplication.start(env, WEB_ON_RANDOM_PORT));
    }

    @Test
    void mainBootsApplication() {
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        try (var spring = mockStatic(SpringApplication.class)) {
            spring.when(() -> SpringApplication.run(KapsulKunciApplication.class, MAIN_ARGS)).thenReturn(context);
            KapsulKunciApplication.main(MAIN_ARGS);
            spring.verify(() -> SpringApplication.run(KapsulKunciApplication.class, MAIN_ARGS));
        }
    }

    @Test
    void appShellConfiguresPage() {
        AppShellSettings settings = mock(AppShellSettings.class);
        new App().configurePage(settings);
        verify(settings).setPageTitle("KapsulKunci");
        verify(settings).addMetaTag(eq("description"), anyString());
        verify(settings).addFavIcon("icon", "icons/favicon.svg", "any");
    }
}
