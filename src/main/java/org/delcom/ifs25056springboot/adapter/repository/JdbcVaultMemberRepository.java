package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;
import org.delcom.ifs25056springboot.domain.repository.IVaultMemberRepository;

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

public class JdbcVaultMemberRepository implements IVaultMemberRepository {
    private static final String COLUMNS = "id, vault_id, name, email, role_id, status";
    private final DataSource dataSource;

    public JdbcVaultMemberRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override public List<VaultMember> findAll() {
        return query("SELECT " + COLUMNS + " FROM vault_members ORDER BY id", null);
    }
    @Override public Optional<VaultMember> findById(Integer id) {
        return query("SELECT " + COLUMNS + " FROM vault_members WHERE id = ?", id).stream().findFirst();
    }
    @Override public List<VaultMember> findByVaultId(int vaultId) {
        return query("SELECT " + COLUMNS + " FROM vault_members WHERE vault_id = ? ORDER BY id", vaultId);
    }
    @Override public List<VaultMember> findByRoleId(int roleId) {
        return query("SELECT " + COLUMNS + " FROM vault_members WHERE role_id = ? ORDER BY id", roleId);
    }
    @Override public List<VaultMember> findBy(Predicate<VaultMember> predicate) {
        return findAll().stream().filter(predicate).toList();
    }
    @Override public VaultMember save(VaultMember member) { return saveNew(member); }

    @Override
    public VaultMember saveNew(VaultMember member) {
        String sql = "INSERT INTO vault_members (vault_id, name, email, role_id, status) VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, member.getVaultId());
            statement.setString(2, member.getName());
            statement.setString(3, member.getEmail());
            statement.setInt(4, member.getRoleId());
            statement.setString(5, member.getStatus().name());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new IllegalStateException("Database tidak mengembalikan ID anggota baru");
                }
                return findById(keys.getInt(1)).orElseThrow(
                        () -> new IllegalStateException("Database tidak dapat membaca anggota baru"));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan anggota", ex);
        }
    }

    @Override
    public void update(VaultMember member) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE vault_members SET name = ?, email = ?, role_id = ?, status = ? WHERE id = ?")) {
            statement.setString(1, member.getName());
            statement.setString(2, member.getEmail());
            statement.setInt(3, member.getRoleId());
            statement.setString(4, member.getStatus().name());
            statement.setInt(5, member.getId());
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui anggota", ex);
        }
    }

    @Override
    public boolean deleteById(Integer id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM vault_members WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus anggota", ex);
        }
    }

    @Override
    public void deleteByVaultId(int vaultId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM vault_members WHERE vault_id = ?")) {
            statement.setInt(1, vaultId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus anggota kapsul", ex);
        }
    }

    @Override
    public void deleteByRoleId(int roleId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM vault_members WHERE role_id = ?")) {
            statement.setInt(1, roleId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus anggota peran", ex);
        }
    }

    @Override
    public boolean markLeft(int memberId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "UPDATE vault_members SET status = ? WHERE id = ? AND status = ?")) {
            statement.setString(1, VaultMemberStatus.LEFT.name());
            statement.setInt(2, memberId);
            statement.setString(3, VaultMemberStatus.ACTIVE.name());
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menandai anggota keluar", ex);
        }
    }

    private List<VaultMember> query(String sql, Integer parameter) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (parameter != null) {
                statement.setInt(1, parameter);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<VaultMember> members = new ArrayList<>();
                while (result.next()) {
                    members.add(new VaultMember(result.getInt("id"), result.getInt("vault_id"),
                            result.getString("name"), result.getString("email"), result.getInt("role_id"),
                            VaultMemberStatus.valueOf(result.getString("status"))));
                }
                return members;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membaca anggota", ex);
        }
    }
}
