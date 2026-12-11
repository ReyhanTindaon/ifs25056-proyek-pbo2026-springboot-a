package org.delcom.ifs25056springboot.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.delcom.ifs25056springboot.adapter.ai.DemoFairnessService;
import org.delcom.ifs25056springboot.adapter.ai.OpenAiFairnessService;
import org.delcom.ifs25056springboot.adapter.presenter.SvgCharts;
import org.delcom.ifs25056springboot.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcContributionReviewRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.adapter.repository.SchemaInitializer;
import org.delcom.ifs25056springboot.adapter.security.BcryptPasswordHasher;
import org.delcom.ifs25056springboot.adapter.security.VaultCipher;
import org.delcom.ifs25056springboot.adapter.storage.FileStorage;
import org.delcom.ifs25056springboot.domain.repository.IPasswordHasher;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;
import org.delcom.ifs25056springboot.domain.repository.IContributionReviewRepository;
import org.delcom.ifs25056springboot.domain.repository.IMemberRoleRepository;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultMemberRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultCipher;
import org.delcom.ifs25056springboot.domain.repository.IVaultMessageRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.domain.repository.IVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.usecase.AuthUseCase;
import org.delcom.ifs25056springboot.usecase.UserUseCase;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.VaultMessageUseCase;
import org.delcom.ifs25056springboot.usecase.ReleaseUseCase;
import org.delcom.ifs25056springboot.usecase.EquityCalculator;
import org.delcom.ifs25056springboot.usecase.FairnessAnalyzer;
import org.delcom.ifs25056springboot.usecase.ExitSimulator;
import org.delcom.ifs25056springboot.usecase.FairnessAiUseCase;
import org.delcom.ifs25056springboot.usecase.IFairnessAiService;
import org.delcom.ifs25056springboot.usecase.DashboardUseCase;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.core.annotation.Order;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Configuration
@EnableScheduling
public class AppConfig {
    @Bean
    public IUserRepository userRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcUserRepository(dataSource);
    }

    @Bean
    public IVaultRepository vaultRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcVaultRepository(dataSource);
    }

    @Bean
    public IMemberRoleRepository memberRoleRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcMemberRoleRepository(dataSource);
    }

    @Bean
    public IVaultMemberRepository vaultMemberRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcVaultMemberRepository(dataSource);
    }

    @Bean
    public IContributionRepository contributionRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcContributionRepository(dataSource);
    }

    @Bean
    public IContributionReviewRepository contributionReviewRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcContributionReviewRepository(dataSource);
    }

    @Bean
    public IVaultMessageRepository vaultMessageRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcVaultMessageRepository(dataSource);
    }

    @Bean
    public IVaultGuardianApprovalRepository vaultGuardianApprovalRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcVaultGuardianApprovalRepository(dataSource);
    }

    @Bean
    public IVaultShareSnapshotRepository vaultShareSnapshotRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcVaultShareSnapshotRepository(dataSource);
    }

    @Bean
    public IVaultCipher vaultCipher(@Value("${app.vault-secret:}") String secret) {
        return new VaultCipher(secret);
    }

    @Bean
    public IPasswordHasher passwordHasher() {
        return new BcryptPasswordHasher();
    }

    @Bean
    public AuthUseCase authUseCase(IUserRepository userRepository, IPasswordHasher passwordHasher) {
        return new AuthUseCase(userRepository, passwordHasher);
    }

    @Bean
    public UserUseCase userUseCase(IUserRepository userRepository, IPasswordHasher passwordHasher) {
        return new UserUseCase(userRepository, passwordHasher);
    }

    @Bean
    public VaultUseCase vaultUseCase(IVaultRepository vaultRepository, IMemberRoleRepository roles,
                                     IVaultMemberRepository members, IVaultMessageRepository messages,
                                     IUserRepository users, Clock applicationClock) {
        return new VaultUseCase(vaultRepository, roles, members, messages, users, applicationClock);
    }

    @Bean
    public ReleaseUseCase releaseUseCase(IVaultRepository vaults, IVaultMemberRepository members,
                                         IMemberRoleRepository roles, IContributionRepository contributions,
                                         IVaultGuardianApprovalRepository approvals,
                                         IVaultShareSnapshotRepository snapshots, VaultUseCase vaultUseCase,
                                         EquityCalculator calculator, Clock applicationClock) {
        return new ReleaseUseCase(vaults, members, roles, contributions, approvals, snapshots, vaultUseCase,
                calculator, applicationClock);
    }

    @Bean
    public DashboardUseCase dashboardUseCase(VaultUseCase vaultUseCase,
                                             ContributionUseCase contributionUseCase,
                                             FairnessAnalyzer fairnessAnalyzer, ReleaseUseCase releaseUseCase,
                                             Clock applicationClock) {
        return new DashboardUseCase(vaultUseCase, contributionUseCase, fairnessAnalyzer, releaseUseCase,
                applicationClock);
    }

    @Bean
    public SvgCharts svgCharts() {
        return new SvgCharts();
    }

    @Bean
    public VaultMessageUseCase vaultMessageUseCase(IVaultMessageRepository messages, IVaultCipher cipher,
                                                   VaultUseCase vaultUseCase, Clock applicationClock) {
        return new VaultMessageUseCase(messages, cipher, vaultUseCase, applicationClock);
    }

    @Bean
    public Clock applicationClock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public EquityCalculator equityCalculator() {
        return new EquityCalculator();
    }

    @Bean
    public FairnessAnalyzer fairnessAnalyzer(Clock applicationClock) {
        return new FairnessAnalyzer(applicationClock);
    }

    @Bean
    public ExitSimulator exitSimulator(EquityCalculator calculator) {
        return new ExitSimulator(calculator);
    }

    @Bean
    public IFairnessAiService fairnessAiService(@Value("${OPENAI_ENDPOINT:}") String endpoint,
                                                @Value("${OPENAI_KEY:}") String apiKey,
                                                @Value("${OPENAI_MODEL:}") String model) {
        if (blank(endpoint) && blank(apiKey) && blank(model)) {
            return new DemoFairnessService();
        }
        if (blank(endpoint) || blank(apiKey) || blank(model)) {
            throw new IllegalStateException("OPENAI_ENDPOINT, OPENAI_KEY, dan OPENAI_MODEL harus diisi bersama");
        }
        return new OpenAiFairnessService(RestClient.builder().build(), new ObjectMapper(),
                endpoint.strip(), apiKey.strip(), model.strip());
    }

    @Bean
    public FairnessAiUseCase fairnessAiUseCase(IFairnessAiService aiService) {
        return new FairnessAiUseCase(aiService);
    }

    @Bean
    public ContributionUseCase contributionUseCase(IContributionRepository contributions,
                                                   IContributionReviewRepository reviews,
                                                   VaultUseCase vaultUseCase, IVaultMemberRepository members,
                                                   IMemberRoleRepository roles, FileStorage fileStorage,
                                                   Clock applicationClock, EquityCalculator calculator) {
        return new ContributionUseCase(contributions, reviews, vaultUseCase, members, roles,
                fileStorage, applicationClock, calculator);
    }

    @Bean
    public FileStorage fileStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        return new FileStorage(Path.of(uploadDir));
    }

    @Order(1)
    @Bean
    public ApplicationRunner seedRootAdmin(
            AuthUseCase authUseCase,
            VaultUseCase vaultUseCase,
            @Value("${app.root-username:admin}") String username,
            @Value("${app.root-password:admin}") String password
    ) {
        return args -> {
            User admin = authUseCase.ensureRootAdmin(username, password);
            String sampleName = "Kapsul Demo Equity & Royalty";
            Vault vault = vaultUseCase.listVaults(admin).stream()
                    .filter(item -> item.getName().equals(sampleName))
                    .findFirst()
                    .orElseGet(() -> vaultUseCase.createVault(admin, sampleName,
                            "Contoh pembagian ekuitas, kontribusi, kewajaran, dan royalti."));
            if (vault.getStatus() != VaultStatus.DRAFT) {
                return;
            }
            List<MemberRole> roles = new ArrayList<>(vaultUseCase.listRoles(vault.getId(), admin));
            MemberRole founder = ensureRole(vault, admin, vaultUseCase, roles, "Pendiri",
                    new BigDecimal("150000"));
            MemberRole developer = ensureRole(vault, admin, vaultUseCase, roles, "Pengembang",
                    new BigDecimal("100000"));
            MemberRole creator = ensureRole(vault, admin, vaultUseCase, roles, "Kreator",
                    new BigDecimal("125000"));
            MemberRole analyst = ensureRole(vault, admin, vaultUseCase, roles, "Analis",
                    new BigDecimal("90000"));
            List<VaultMember> members = new ArrayList<>(vaultUseCase.listMembers(vault.getId(), admin));
            ensureMember(vault, admin, vaultUseCase, members, "Ayu", "ayu@example.test", founder);
            ensureMember(vault, admin, vaultUseCase, members, "Bima", "bima@example.test", developer);
            ensureMember(vault, admin, vaultUseCase, members, "Citra", "citra@example.test", creator);
            ensureMember(vault, admin, vaultUseCase, members, "Danu", null, analyst);
        };
    }

    @Order(2)
    @Bean
    public ApplicationRunner seedExampleContributions(AuthUseCase authUseCase, VaultUseCase vaultUseCase,
                                                       IContributionRepository contributions,
                                                       IContributionReviewRepository reviews,
                                                       IVaultMemberRepository members,
                                                       @Value("${app.root-username:admin}") String username,
                                                       @Value("${app.root-password:admin}") String password) {
        return args -> {
            User admin = authUseCase.login(username, password);
            var sample = vaultUseCase.listVaults(admin).stream()
                    .filter(vault -> vault.getName().equals("Kapsul Demo Equity & Royalty"))
                    .findFirst().orElseThrow();
            seedContributions(sample.getId(), members.findByVaultId(sample.getId()), contributions, reviews);
        };
    }

    @Order(3)
    @Bean
    public ApplicationRunner seedDemoMessages(AuthUseCase authUseCase, VaultUseCase vaultUseCase,
                                               VaultMessageUseCase messageUseCase,
                                               @Value("${app.root-username:admin}") String username,
                                               @Value("${app.root-password:admin}") String password) {
        return args -> {
            User admin = authUseCase.login(username, password);
            Vault sample = vaultUseCase.listVaults(admin).stream()
                    .filter(vault -> vault.getName().equals("Kapsul Demo Equity & Royalty"))
                    .findFirst().orElseThrow();
            List<VaultMember> members = vaultUseCase.listMembers(sample.getId(), admin);
            seedMessageIfMissing(sample.getId(), admin, messageUseCase, null, "Pesan untuk semua anggota",
                    "Ini adalah pesan contoh bersama yang hanya dapat dibuka setelah kapsul dirilis.");
            seedMessageIfMissing(sample.getId(), admin, messageUseCase, members.get(0).getId(),
                    "Petunjuk aset digital", "Simpan dokumentasi aset di tempat yang disepakati para anggota.");
        };
    }

    @Order(4)
    @Bean
    public ApplicationRunner seedReleasedDemoVault(
            AuthUseCase authUseCase, VaultUseCase vaultUseCase, ReleaseUseCase releaseUseCase,
            IContributionRepository contributions, IContributionReviewRepository reviews,
            IVaultRepository vaultRepository, IVaultShareSnapshotRepository snapshots,
            VaultMessageUseCase messageUseCase, EquityCalculator calculator, Clock applicationClock,
            @Value("${app.root-username:admin}") String username,
            @Value("${app.root-password:admin}") String password) {
        return args -> {
            User admin = authUseCase.login(username, password);
            String sampleName = "Kapsul Demo Dirilis";
            if (vaultUseCase.listVaults(admin).stream().anyMatch(vault -> vault.getName().equals(sampleName))) {
                return;
            }

            Vault vault = vaultUseCase.createVault(admin, sampleName,
                    "Contoh kapsul yang sudah dirilis beserta snapshot pembagian hak.");
            MemberRole founder = vaultUseCase.createRole(vault.getId(), admin, "Pendiri",
                    new BigDecimal("150000"));
            MemberRole developer = vaultUseCase.createRole(vault.getId(), admin, "Pengembang",
                    new BigDecimal("100000"));
            MemberRole guardian = vaultUseCase.createRole(vault.getId(), admin, "Wali",
                    new BigDecimal("80000"));
            MemberRole executor = vaultUseCase.createRole(vault.getId(), admin, "Executor",
                    new BigDecimal("120000"));
            List<VaultMember> members = List.of(
                    vaultUseCase.createMember(vault.getId(), admin, "Raka", "raka@example.test", founder.getId()),
                    vaultUseCase.createMember(vault.getId(), admin, "Sari", "sari@example.test", developer.getId()),
                    vaultUseCase.createMember(vault.getId(), admin, "Nanda", "nanda@example.test", guardian.getId()),
                    vaultUseCase.createMember(vault.getId(), admin, "Tono", "tono@example.test", executor.getId()));
            List<MemberRole> roles = List.of(founder, developer, guardian, executor);
            LocalDate today = LocalDate.now(applicationClock);
            List<ContributionSeed> releasedSeeds = List.of(
                    new ContributionSeed(0, ContributionType.HOURS, today.minusDays(18),
                            new BigDecimal("12"), null, "Jam kerja fondasi demo dirilis", ContributionStatus.VERIFIED),
                    new ContributionSeed(1, ContributionType.CAPITAL, today.minusDays(15),
                            null, new BigDecimal("600000"), "Modal demo dirilis", ContributionStatus.VERIFIED),
                    new ContributionSeed(2, ContributionType.IP, today.minusDays(12),
                            null, new BigDecimal("250000"), "Kekayaan intelektual demo dirilis",
                            ContributionStatus.VERIFIED),
                    new ContributionSeed(3, ContributionType.HOURS, today.minusDays(10),
                            new BigDecimal("8"), null, "Pengujian demo dirilis", ContributionStatus.VERIFIED));
            seedContributions(vault.getId(), members, contributions, reviews, releasedSeeds);
            vaultUseCase.updateCalculatorSettings(vault.getId(), admin, new RiskWeights(),
                    new BigDecimal("10.00"), new BigDecimal("1500000.00"));
            messageUseCase.write(vault.getId(), admin, null, "Pesan contoh yang sudah dirilis",
                    "Pesan ini dapat dibuka karena kapsul contoh sudah dirilis.");
            LocalDateTime releasedAt = LocalDateTime.now(applicationClock);
            releaseUseCase.setCondition(vault.getId(), admin, ReleaseCondition.date(releasedAt.minusMinutes(1)));
            Vault sealed = vaultUseCase.seal(vault.getId(), admin);
            List<VaultShareSnapshot> finalShares = calculator.calculate(members, roles,
                            contributions.findByVaultId(vault.getId()), sealed.getRiskWeights(),
                            sealed.getRoyaltyPoolPercent(), sealed.getRoyaltyRevenue()).stream()
                    .map(allocation -> new VaultShareSnapshot(vault.getId(), allocation.memberId(),
                            allocation.sharePercent(), releasedAt)).toList();
            snapshots.replaceForVault(vault.getId(), finalShares);
            sealed.release(releasedAt);
            vaultRepository.update(sealed);
        };
    }

    private static void seedContributions(int vaultId, List<VaultMember> sampleMembers,
                                          IContributionRepository contributions,
                                          IContributionReviewRepository reviews) {
        seedContributions(vaultId, sampleMembers, contributions, reviews,
                demoContributionSeeds(LocalDate.now()));
    }

    private static void seedContributions(int vaultId, List<VaultMember> sampleMembers,
                                          IContributionRepository contributions,
                                          IContributionReviewRepository reviews,
                                          List<ContributionSeed> seeds) {
        if (sampleMembers.size() < 3) {
            throw new IllegalStateException("Data anggota kapsul contoh tidak lengkap");
        }
        LocalDateTime now = LocalDateTime.now();
        Set<String> existingDescriptions = new HashSet<>(contributions.findByVaultId(vaultId).stream()
                .map(Contribution::getDescription).toList());
        for (ContributionSeed seed : seeds) {
            if (!existingDescriptions.add(seed.description())) {
                continue;
            }
            VaultMember contributor = sampleMembers.get(seed.memberIndex());
            Contribution saved = contributions.saveNew(new Contribution(0, vaultId, contributor.getId(), seed.type(),
                    seed.date(), seed.hours(), seed.amount(), seed.description(), null, seed.status(), now));
            if (seed.status() != ContributionStatus.PENDING) {
                VaultMember reviewer = sampleMembers.stream()
                        .filter(member -> member.getId() != contributor.getId()).findFirst().orElseThrow();
                ReviewDecision decision = seed.status() == ContributionStatus.VERIFIED
                        ? ReviewDecision.APPROVE : ReviewDecision.REJECT;
                reviews.saveNew(new ContributionReview(0, saved.getId(), reviewer.getId(), decision,
                        "Keputusan seed contoh", now));
            }
        }
    }

    private static List<ContributionSeed> demoContributionSeeds(LocalDate today) {
        return List.of(
                new ContributionSeed(0, ContributionType.HOURS, today.minusDays(5), new BigDecimal("6"), null,
                        "Perencanaan produk", ContributionStatus.VERIFIED),
                new ContributionSeed(0, ContributionType.CAPITAL, today.minusDays(4), null, new BigDecimal("500000"),
                        "Modal awal", ContributionStatus.PENDING),
                new ContributionSeed(0, ContributionType.IP, today.minusDays(3), null, new BigDecimal("250000"),
                        "Rancangan identitas", ContributionStatus.REJECTED),
                new ContributionSeed(1, ContributionType.HOURS, today.minusDays(5), new BigDecimal("8"), null,
                        "Implementasi backend", ContributionStatus.VERIFIED),
                new ContributionSeed(1, ContributionType.CAPITAL, today.minusDays(3), null, new BigDecimal("150000"),
                        "Pembelian perangkat", ContributionStatus.VERIFIED),
                new ContributionSeed(1, ContributionType.IP, today.minusDays(2), null, new BigDecimal("200000"),
                        "Dokumentasi teknis", ContributionStatus.PENDING),
                new ContributionSeed(2, ContributionType.HOURS, today.minusDays(4), new BigDecimal("20"), null,
                        "Jam kerja tidak wajar untuk latihan validasi", ContributionStatus.PENDING),
                new ContributionSeed(2, ContributionType.CAPITAL, today.minusDays(2), null, new BigDecimal("100000"),
                        "Biaya riset", ContributionStatus.VERIFIED),
                new ContributionSeed(2, ContributionType.IP, today.minusDays(1), null, new BigDecimal("300000"),
                        "Konsep materi", ContributionStatus.PENDING),
                new ContributionSeed(3, ContributionType.HOURS, today.minusDays(4), new BigDecimal("5"), null,
                        "Pengujian aplikasi", ContributionStatus.REJECTED),
                new ContributionSeed(3, ContributionType.CAPITAL, today.minusDays(2), null, new BigDecimal("75000"),
                        "Biaya layanan", ContributionStatus.PENDING),
                new ContributionSeed(3, ContributionType.IP, today.minusDays(1), null, new BigDecimal("175000"),
                        "Penyuntingan konten", ContributionStatus.VERIFIED),
                new ContributionSeed(1, ContributionType.HOURS, today.minusDays(1), new BigDecimal("4"),
                        new BigDecimal("1000"), "Tarif implisit sangat rendah (contoh kewajaran)",
                        ContributionStatus.PENDING));
    }

    private static MemberRole ensureRole(Vault vault, User admin, VaultUseCase vaultUseCase,
                                         List<MemberRole> knownRoles, String name, BigDecimal hourlyRate) {
        MemberRole role = knownRoles.stream().filter(item -> item.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (role == null) {
            role = vaultUseCase.createRole(vault.getId(), admin, name, hourlyRate);
            knownRoles.add(role);
        }
        return role;
    }

    private static void ensureMember(Vault vault, User admin, VaultUseCase vaultUseCase,
                                     List<VaultMember> knownMembers, String name, String email, MemberRole role) {
        VaultMember member = knownMembers.stream().filter(item -> item.getName().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (member == null) {
            knownMembers.add(vaultUseCase.createMember(vault.getId(), admin, name, email, role.getId()));
        } else if (member.getRoleId() != role.getId()) {
            vaultUseCase.updateMember(vault.getId(), member.getId(), admin,
                    member.getName(), member.getEmail(), role.getId());
        }
    }

    private static void seedMessageIfMissing(int vaultId, User admin, VaultMessageUseCase messageUseCase,
                                             Integer recipientMemberId, String title, String body) {
        boolean exists = messageUseCase.list(vaultId, admin).stream()
                .anyMatch(message -> message.getTitle().equals(title));
        if (!exists) {
            messageUseCase.write(vaultId, admin, recipientMemberId, title, body);
        }
    }

    private record ContributionSeed(int memberIndex, ContributionType type, LocalDate date, BigDecimal hours,
                                    BigDecimal amount, String description, ContributionStatus status) { }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    @Bean
    public FilterRegistrationBean<StaticCacheFilter> staticCacheFilter() {
        FilterRegistrationBean<StaticCacheFilter> registration = new FilterRegistrationBean<>(new StaticCacheFilter());
        registration.addUrlPatterns("/*");
        return registration;
    }

    @Bean
    public WebMvcConfigurer uploadResourceConfigurer(FileStorage storage) {
        return new WebMvcConfigurer() {
            @Override
            public void addResourceHandlers(ResourceHandlerRegistry registry) {
                registry.addResourceHandler("/uploads/**").addResourceLocations(storage.root().toUri().toString());
            }
        };
    }
}
