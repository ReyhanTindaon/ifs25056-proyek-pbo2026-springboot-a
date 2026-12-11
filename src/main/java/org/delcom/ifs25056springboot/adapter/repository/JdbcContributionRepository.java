package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.repository.IContributionRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class JdbcContributionRepository implements IContributionRepository {
    private static final String COLUMNS = "id, vault_id, member_id, type, contribution_date, hours, amount, "
            + "description, evidence_path, status, created_at";
    private final DataSource dataSource;

    public JdbcContributionRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override public List<Contribution> findAll() {
        return query("SELECT " + COLUMNS + " FROM contributions ORDER BY contribution_date DESC, id DESC", null);
    }
    @Override public Optional<Contribution> findById(Integer id) {
        return query("SELECT " + COLUMNS + " FROM contributions WHERE id = ?", id).stream().findFirst();
    }
    @Override public List<Contribution> findByVaultId(int vaultId) {
        return query("SELECT " + COLUMNS + " FROM contributions WHERE vault_id = ? "
                + "ORDER BY contribution_date DESC, id DESC", vaultId);
    }
    @Override public List<Contribution> findBy(Predicate<Contribution> predicate) {
        return findAll().stream().filter(predicate).toList();
    }
    @Override public Contribution save(Contribution contribution) { return saveNew(contribution); }

    @Override
    public Contribution saveNew(Contribution contribution) {
        String sql = "INSERT INTO contributions (vault_id, member_id, type, contribution_date, hours, amount, "
                + "description, evidence_path, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindContribution(statement, contribution, false);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new IllegalStateException("Database tidak mengembalikan ID kontribusi baru");
                }
                return findById(keys.getInt(1)).orElseThrow(
                        () -> new IllegalStateException("Database tidak dapat membaca kontribusi baru"));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan kontribusi", ex);
        }
    }

    @Override
    public void update(Contribution contribution) {
        String sql = "UPDATE contributions SET type = ?, contribution_date = ?, hours = ?, amount = ?, "
                + "description = ?, evidence_path = ?, status = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindContribution(statement, contribution, true);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui kontribusi", ex);
        }
    }

    @Override
    public boolean deleteById(Integer id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM contributions WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus kontribusi", ex);
        }
    }

    private static void bindContribution(PreparedStatement statement, Contribution contribution, boolean updating)
            throws SQLException {
        int i = 1;
        if (!updating) {
            statement.setInt(i++, contribution.getVaultId());
            statement.setInt(i++, contribution.getMemberId());
        }
        statement.setString(i++, contribution.getType().name());
        statement.setDate(i++, Date.valueOf(contribution.getDate()));
        statement.setBigDecimal(i++, contribution.getHours());
        statement.setBigDecimal(i++, contribution.getAmount());
        statement.setString(i++, contribution.getDescription());
        statement.setString(i++, contribution.getEvidencePath());
        statement.setString(i++, contribution.getStatus().name());
        if (!updating) {
            statement.setTimestamp(i, Timestamp.valueOf(contribution.getCreatedAt()));
        } else {
            statement.setInt(i, contribution.getId());
        }
    }

    private List<Contribution> query(String sql, Integer vaultIdOrId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (vaultIdOrId != null) {
                statement.setInt(1, vaultIdOrId);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<Contribution> contributions = new ArrayList<>();
                while (result.next()) {
                    Date date = result.getDate("contribution_date");
                    contributions.add(new Contribution(result.getInt("id"), result.getInt("vault_id"),
                            result.getInt("member_id"), ContributionType.valueOf(result.getString("type")),
                            date == null ? null : date.toLocalDate(), result.getBigDecimal("hours"),
                            result.getBigDecimal("amount"), result.getString("description"),
                            result.getString("evidence_path"), ContributionStatus.valueOf(result.getString("status")),
                            result.getTimestamp("created_at").toLocalDateTime()));
                }
                return contributions;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membaca kontribusi", ex);
        }
    }
}
