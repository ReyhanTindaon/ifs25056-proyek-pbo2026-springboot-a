package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcMemberRoleRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcContributionRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcContributionReviewRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMemberRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultMessageRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultGuardianApprovalRepository;
import org.delcom.ifs25056springboot.adapter.repository.JdbcVaultShareSnapshotRepository;
import org.delcom.ifs25056springboot.adapter.repository.SchemaInitializer;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.VaultGuardianApproval;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Menguji jalur galat repository JDBC dan inisialisasi skema. */
class JdbcFailureTests {
    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) {
            return false;
        } else if (type == int.class) {
            return 0;
        } else if (type == long.class) {
            return 0L;
        }
        return null;
    }

    private static DataSource failing() {
        return proxy(DataSource.class, (self, method, args) -> {
            if (method.getName().equals("getConnection")) {
                throw new SQLException("koneksi putus");
            }
            return defaultValue(method.getReturnType());
        });
    }

    private static DataSource withoutGeneratedKeys() {
        ResultSet keys = proxy(ResultSet.class, (self, method, args) -> defaultValue(method.getReturnType()));
        PreparedStatement statement = proxy(PreparedStatement.class, (self, method, args) -> switch (method.getName()) {
            case "getGeneratedKeys" -> keys;
            case "executeUpdate" -> 1;
            default -> defaultValue(method.getReturnType());
        });
        Connection connection = proxy(Connection.class, (self, method, args) ->
                method.getName().equals("prepareStatement") ? statement : defaultValue(method.getReturnType()));
        return proxy(DataSource.class, (self, method, args) ->
                method.getName().equals("getConnection") ? connection : defaultValue(method.getReturnType()));
    }

    private static DataSource generatedKeysWithoutRow() {
        ResultSet keys = proxy(ResultSet.class, new InvocationHandler() {
            private boolean returned;

            @Override
            public Object invoke(Object self, java.lang.reflect.Method method, Object[] args) {
                if (method.getName().equals("next")) {
                    boolean next = !returned;
                    returned = true;
                    return next;
                }
                if (method.getName().equals("getInt")) {
                    return 999;
                }
                return defaultValue(method.getReturnType());
            }
        });
        ResultSet emptyRows = proxy(ResultSet.class, (self, method, args) -> defaultValue(method.getReturnType()));
        PreparedStatement statement = proxy(PreparedStatement.class, (self, method, args) -> switch (method.getName()) {
            case "getGeneratedKeys" -> keys;
            case "executeUpdate" -> 1;
            case "executeQuery" -> emptyRows;
            default -> defaultValue(method.getReturnType());
        });
        Connection connection = proxy(Connection.class, (self, method, args) ->
                method.getName().equals("prepareStatement") ? statement : defaultValue(method.getReturnType()));
        return proxy(DataSource.class, (self, method, args) ->
                method.getName().equals("getConnection") ? connection : defaultValue(method.getReturnType()));
    }

    @Test
    void userRepositoryReportsConnectionErrors() {
        JdbcUserRepository repo = new JdbcUserRepository(failing());
        assertThrows(IllegalStateException.class, repo::findAll);
        assertThrows(IllegalStateException.class, () -> repo.findById(1));
        assertThrows(IllegalStateException.class, () -> repo.findByUsername("x"));
        assertThrows(IllegalStateException.class, () -> repo.saveNew("a", "h", "n", Role.USER));
        assertThrows(IllegalStateException.class, () -> repo.deleteById(1));
        assertThrows(IllegalStateException.class,
                () -> repo.update(new User(1, "a", "h", "n", Role.USER, null)));
    }

    @Test
    void schemaInitializerReportsConnectionErrors() {
        assertThrows(IllegalStateException.class, () -> SchemaInitializer.initialize(failing()));
    }

    @Test
    void insertWithoutGeneratedKeyIsAnError() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new JdbcUserRepository(withoutGeneratedKeys()).saveNew("a", "h", "n", Role.USER));
        assertTrue(error.getMessage().contains("ID"));
    }

    @Test
    void equityRepositoriesReportConnectionErrors() {
        JdbcVaultRepository vaults = new JdbcVaultRepository(failing());
        JdbcMemberRoleRepository roles = new JdbcMemberRoleRepository(failing());
        JdbcVaultMemberRepository members = new JdbcVaultMemberRepository(failing());
        Vault vault = new Vault(1, 1, "v", null, VaultStatus.DRAFT, BigDecimal.ZERO, BigDecimal.ZERO,
                1, LocalDateTime.now(), new org.delcom.ifs25056springboot.domain.entity.RiskWeights());
        MemberRole role = new MemberRole(1, 1, "r", BigDecimal.ZERO);
        VaultMember member = new VaultMember(1, 1, "m", null, 1);

        assertThrows(IllegalStateException.class, vaults::findAll);
        assertThrows(IllegalStateException.class, () -> vaults.findById(1));
        assertThrows(IllegalStateException.class, () -> vaults.findByUserId(1));
        assertThrows(IllegalStateException.class, () -> vaults.saveNew(vault));
        assertThrows(IllegalStateException.class, () -> vaults.update(vault));
        assertThrows(IllegalStateException.class, () -> vaults.deleteById(1));

        assertThrows(IllegalStateException.class, roles::findAll);
        assertThrows(IllegalStateException.class, () -> roles.findById(1));
        assertThrows(IllegalStateException.class, () -> roles.findByVaultId(1));
        assertThrows(IllegalStateException.class, () -> roles.saveNew(role));
        assertThrows(IllegalStateException.class, () -> roles.update(role));
        assertThrows(IllegalStateException.class, () -> roles.deleteById(1));

        assertThrows(IllegalStateException.class, members::findAll);
        assertThrows(IllegalStateException.class, () -> members.findById(1));
        assertThrows(IllegalStateException.class, () -> members.findByVaultId(1));
        assertThrows(IllegalStateException.class, () -> members.findByRoleId(1));
        assertThrows(IllegalStateException.class, () -> members.saveNew(member));
        assertThrows(IllegalStateException.class, () -> members.update(member));
        assertThrows(IllegalStateException.class, () -> members.deleteById(1));
        assertThrows(IllegalStateException.class, () -> members.deleteByVaultId(1));
        assertThrows(IllegalStateException.class, () -> members.deleteByRoleId(1));
        assertThrows(IllegalStateException.class, () -> members.markLeft(1));
    }

    @Test
    void equityInsertWithoutGeneratedKeysIsAnError() {
        Vault vault = new Vault(1, 1, "v", null, VaultStatus.DRAFT, BigDecimal.ZERO, BigDecimal.ZERO,
                1, LocalDateTime.now(), new org.delcom.ifs25056springboot.domain.entity.RiskWeights());
        assertThrows(IllegalStateException.class, () -> new JdbcVaultRepository(withoutGeneratedKeys()).saveNew(vault));
        assertThrows(IllegalStateException.class, () -> new JdbcMemberRoleRepository(withoutGeneratedKeys())
                .saveNew(new MemberRole(1, 1, "r", BigDecimal.ZERO)));
        assertThrows(IllegalStateException.class, () -> new JdbcVaultMemberRepository(withoutGeneratedKeys())
                .saveNew(new VaultMember(1, 1, "m", null, 1)));
    }

    @Test
    void equityInsertCannotReadBackGeneratedRow() {
        Vault vault = new Vault(1, 1, "v", null, VaultStatus.DRAFT, BigDecimal.ZERO, BigDecimal.ZERO,
                1, LocalDateTime.now(), new org.delcom.ifs25056springboot.domain.entity.RiskWeights());
        assertThrows(IllegalStateException.class, () -> new JdbcVaultRepository(generatedKeysWithoutRow()).saveNew(vault));
        assertThrows(IllegalStateException.class, () -> new JdbcMemberRoleRepository(generatedKeysWithoutRow())
                .saveNew(new MemberRole(1, 1, "r", BigDecimal.ZERO)));
        assertThrows(IllegalStateException.class, () -> new JdbcVaultMemberRepository(generatedKeysWithoutRow())
                .saveNew(new VaultMember(1, 1, "m", null, 1)));
    }

    @Test
    void contributionRepositoriesReportConnectionErrors() {
        JdbcContributionRepository contributions = new JdbcContributionRepository(failing());
        JdbcContributionReviewRepository reviews = new JdbcContributionReviewRepository(failing());
        Contribution contribution = contribution();
        ContributionReview review = review();

        assertThrows(IllegalStateException.class, contributions::findAll);
        assertThrows(IllegalStateException.class, () -> contributions.findById(1));
        assertThrows(IllegalStateException.class, () -> contributions.findByVaultId(1));
        assertThrows(IllegalStateException.class, () -> contributions.saveNew(contribution));
        assertThrows(IllegalStateException.class, () -> contributions.update(contribution));
        assertThrows(IllegalStateException.class, () -> contributions.deleteById(1));

        assertThrows(IllegalStateException.class, reviews::findAll);
        assertThrows(IllegalStateException.class, () -> reviews.findById(1));
        assertThrows(IllegalStateException.class, () -> reviews.findByContributionId(1));
        assertThrows(IllegalStateException.class, () -> reviews.findByContributionAndReviewer(1, 1));
        assertThrows(IllegalStateException.class, () -> reviews.saveNew(review));
        assertThrows(IllegalStateException.class, () -> reviews.deleteById(1));
        assertThrows(IllegalStateException.class, () -> reviews.deleteByContributionId(1));
    }

    @Test
    void contributionInsertWithoutGeneratedKeysOrReadBackRowFailsClearly() {
        assertThrows(IllegalStateException.class,
                () -> new JdbcContributionRepository(withoutGeneratedKeys()).saveNew(contribution()));
        assertThrows(IllegalStateException.class,
                () -> new JdbcContributionReviewRepository(withoutGeneratedKeys()).saveNew(review()));
        assertThrows(IllegalStateException.class,
                () -> new JdbcContributionRepository(generatedKeysWithoutRow()).saveNew(contribution()));
        assertThrows(IllegalStateException.class,
                () -> new JdbcContributionReviewRepository(generatedKeysWithoutRow()).saveNew(review()));
    }

    @Test
    void vaultMessageRepositoryReportsConnectionErrors() {
        JdbcVaultMessageRepository messages = new JdbcVaultMessageRepository(failing());
        VaultMessage message = new VaultMessage(1, 1, null, "title", "encrypted", LocalDateTime.now());
        assertThrows(IllegalStateException.class, messages::findAll);
        assertThrows(IllegalStateException.class, () -> messages.findById(1));
        assertThrows(IllegalStateException.class, () -> messages.findByVaultId(1));
        assertThrows(IllegalStateException.class, () -> messages.findBy(item -> true));
        assertThrows(IllegalStateException.class, () -> messages.saveNew(message));
        assertThrows(IllegalStateException.class, () -> messages.update(message));
        assertThrows(IllegalStateException.class, () -> messages.deleteById(1));
    }

    @Test
    void vaultMessageInsertRequiresGeneratedKeyAndReadableRow() {
        VaultMessage message = new VaultMessage(1, 1, null, "title", "encrypted", LocalDateTime.now());
        assertThrows(IllegalStateException.class,
                () -> new JdbcVaultMessageRepository(withoutGeneratedKeys()).saveNew(message));
        assertThrows(IllegalStateException.class,
                () -> new JdbcVaultMessageRepository(generatedKeysWithoutRow()).saveNew(message));
    }

    @Test
    void releaseRepositoriesReportConnectionErrors() {
        JdbcVaultGuardianApprovalRepository approvals = new JdbcVaultGuardianApprovalRepository(failing());
        JdbcVaultShareSnapshotRepository snapshots = new JdbcVaultShareSnapshotRepository(failing());
        VaultGuardianApproval approval = new VaultGuardianApproval(1, 2, LocalDateTime.now());
        VaultShareSnapshot snapshot = new VaultShareSnapshot(1, 2, BigDecimal.ONE, LocalDateTime.now());

        assertThrows(IllegalStateException.class, () -> approvals.findByVaultId(1));
        assertThrows(IllegalStateException.class, () -> approvals.findByVaultAndMember(1, 2));
        assertThrows(IllegalStateException.class, () -> approvals.saveNew(approval));
        assertThrows(IllegalStateException.class, () -> approvals.deleteByVaultId(1));

        assertThrows(IllegalStateException.class, () -> snapshots.findByVaultId(1));
        assertThrows(IllegalStateException.class, () -> snapshots.replaceForVault(1, List.of(snapshot)));
        assertThrows(IllegalStateException.class, () -> snapshots.deleteByVaultId(1));
    }

    private static Contribution contribution() {
        return new Contribution(1, 1, 1, ContributionType.HOURS, LocalDate.of(2026, 12, 1),
                BigDecimal.ONE, null, null, null, ContributionStatus.PENDING, LocalDateTime.now());
    }

    private static ContributionReview review() {
        return new ContributionReview(1, 1, 2, ReviewDecision.APPROVE, null, LocalDateTime.now());
    }
}
