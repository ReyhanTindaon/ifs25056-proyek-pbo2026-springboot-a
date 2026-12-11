package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.repository.IMemberRoleRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class JdbcMemberRoleRepository implements IMemberRoleRepository {
    private static final String COLUMNS = "id, vault_id, name, hourly_rate";
    private final DataSource dataSource;

    public JdbcMemberRoleRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override public List<MemberRole> findAll() { return query("SELECT " + COLUMNS + " FROM vault_roles ORDER BY id", null); }
    @Override public Optional<MemberRole> findById(Integer id) {
        return query("SELECT " + COLUMNS + " FROM vault_roles WHERE id = ?", id).stream().findFirst();
    }
    @Override public List<MemberRole> findByVaultId(int vaultId) {
        return query("SELECT " + COLUMNS + " FROM vault_roles WHERE vault_id = ? ORDER BY id", vaultId);
    }
    @Override public List<MemberRole> findBy(Predicate<MemberRole> predicate) {
        return findAll().stream().filter(predicate).toList();
    }
    @Override public MemberRole save(MemberRole role) { return saveNew(role); }

    @Override
    public MemberRole saveNew(MemberRole role) {
        String sql = "INSERT INTO vault_roles (vault_id, name, hourly_rate) VALUES (?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, role.getVaultId());
            statement.setString(2, role.getName());
            statement.setBigDecimal(3, role.getHourlyRate());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new IllegalStateException("Database tidak mengembalikan ID peran baru");
                }
                return findById(keys.getInt(1)).orElseThrow(
                        () -> new IllegalStateException("Database tidak dapat membaca peran baru"));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan peran", ex);
        }
    }

    @Override
    public void update(MemberRole role) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE vault_roles SET name = ?, hourly_rate = ? WHERE id = ?")) {
            statement.setString(1, role.getName());
            statement.setBigDecimal(2, role.getHourlyRate());
            statement.setInt(3, role.getId());
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui peran", ex);
        }
    }

    @Override
    public boolean deleteById(Integer id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM vault_roles WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus peran", ex);
        }
    }

    private List<MemberRole> query(String sql, Integer vaultId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (vaultId != null) {
                statement.setInt(1, vaultId);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<MemberRole> roles = new ArrayList<>();
                while (result.next()) {
                    roles.add(new MemberRole(result.getInt("id"), result.getInt("vault_id"),
                            result.getString("name"), result.getBigDecimal("hourly_rate")));
                }
                return roles;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membaca peran", ex);
        }
    }
}
