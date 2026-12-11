package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.repository.IVaultRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class JdbcVaultRepository implements IVaultRepository {
    private static final String COLUMNS = "id, user_id, name, description, status, royalty_pool_percent, "
            + "royalty_revenue, required_approvals, created_at, risk_hours, risk_capital, risk_ip, "
            + "release_condition_type, release_at, inactivity_days, guardian_approval_threshold, last_check_in, released_at";
    private final DataSource dataSource;

    public JdbcVaultRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override public List<Vault> findAll() { return query("SELECT " + COLUMNS + " FROM vaults ORDER BY id", null); }
    @Override public Optional<Vault> findById(Integer id) {
        return query("SELECT " + COLUMNS + " FROM vaults WHERE id = ?", id).stream().findFirst();
    }
    @Override public List<Vault> findByUserId(int userId) {
        return query("SELECT " + COLUMNS + " FROM vaults WHERE user_id = ? ORDER BY id", userId);
    }
    @Override public List<Vault> findBy(Predicate<Vault> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public Vault save(Vault vault) {
        return saveNew(vault);
    }

    @Override
    public Vault saveNew(Vault vault) {
        String sql = "INSERT INTO vaults (user_id, name, description, status, royalty_pool_percent, royalty_revenue, "
                + "required_approvals, created_at, risk_hours, risk_capital, risk_ip, release_condition_type, "
                + "release_at, inactivity_days, guardian_approval_threshold, last_check_in, released_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, vault, false);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new IllegalStateException("Database tidak mengembalikan ID kapsul baru");
                }
                return findById(keys.getInt(1)).orElseThrow(
                        () -> new IllegalStateException("Database tidak dapat membaca kapsul baru"));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan kapsul", ex);
        }
    }

    @Override
    public void update(Vault vault) {
        String sql = "UPDATE vaults SET name = ?, description = ?, status = ?, royalty_pool_percent = ?, "
                + "royalty_revenue = ?, required_approvals = ?, risk_hours = ?, risk_capital = ?, risk_ip = ?, "
                + "release_condition_type = ?, release_at = ?, inactivity_days = ?, guardian_approval_threshold = ?, "
                + "last_check_in = ?, released_at = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, vault, true);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui kapsul", ex);
        }
    }

    @Override
    public boolean deleteById(Integer id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM vaults WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus kapsul", ex);
        }
    }

    private static void bind(PreparedStatement statement, Vault vault, boolean updating) throws SQLException {
        int index = 1;
        if (!updating) {
            statement.setInt(index++, vault.getUserId());
        }
        statement.setString(index++, vault.getName());
        statement.setString(index++, vault.getDescription());
        statement.setString(index++, vault.getStatus().name());
        statement.setBigDecimal(index++, vault.getRoyaltyPoolPercent());
        statement.setBigDecimal(index++, vault.getRoyaltyRevenue());
        statement.setInt(index++, vault.getRequiredApprovals());
        if (!updating) {
            statement.setTimestamp(index++, Timestamp.valueOf(vault.getCreatedAt()));
        }
        statement.setBigDecimal(index++, vault.getRiskWeights().getHours());
        statement.setBigDecimal(index++, vault.getRiskWeights().getCapital());
        statement.setBigDecimal(index++, vault.getRiskWeights().getIp());
        ReleaseCondition condition = vault.getReleaseCondition();
        if (condition == null) {
            statement.setNull(index++, Types.VARCHAR);
            statement.setNull(index++, Types.TIMESTAMP);
            statement.setNull(index++, Types.INTEGER);
            statement.setNull(index++, Types.INTEGER);
        } else {
            statement.setString(index++, condition.type().name());
            setTimestamp(statement, index++, condition.releaseAt());
            setInteger(statement, index++, condition.inactivityDays());
            setInteger(statement, index++, condition.requiredApprovals());
        }
        setTimestamp(statement, index++, vault.getLastCheckIn());
        setTimestamp(statement, index++, vault.getReleasedAt());
        if (updating) {
            statement.setInt(index, vault.getId());
        }
    }

    private List<Vault> query(String sql, Integer userId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (userId != null) {
                statement.setInt(1, userId);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<Vault> vaults = new ArrayList<>();
                while (result.next()) {
                    String conditionType = result.getString("release_condition_type");
                    ReleaseCondition condition = conditionType == null ? null : new ReleaseCondition(
                            ReleaseCondition.Type.valueOf(conditionType), localDateTime(result, "release_at"),
                            nullableInt(result, "inactivity_days"),
                            nullableInt(result, "guardian_approval_threshold"));
                    vaults.add(new Vault(result.getInt("id"), result.getInt("user_id"), result.getString("name"),
                            result.getString("description"), VaultStatus.valueOf(result.getString("status")),
                            result.getBigDecimal("royalty_pool_percent"), result.getBigDecimal("royalty_revenue"),
                            result.getInt("required_approvals"), result.getTimestamp("created_at").toLocalDateTime(),
                            new RiskWeights(result.getBigDecimal("risk_hours"), result.getBigDecimal("risk_capital"),
                                    result.getBigDecimal("risk_ip")), condition, localDateTime(result, "last_check_in"),
                            localDateTime(result, "released_at")));
                }
                return vaults;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membaca kapsul", ex);
        }
    }

    private static void setTimestamp(PreparedStatement statement, int index, java.time.LocalDateTime value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.TIMESTAMP);
        } else {
            statement.setTimestamp(index, Timestamp.valueOf(value));
        }
    }

    private static void setInteger(PreparedStatement statement, int index, Integer value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static java.time.LocalDateTime localDateTime(ResultSet result, String column) throws SQLException {
        Timestamp value = result.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }

    private static Integer nullableInt(ResultSet result, String column) throws SQLException {
        int value = result.getInt(column);
        return result.wasNull() ? null : value;
    }
}
