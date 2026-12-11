package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.repository.IVaultShareSnapshotRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class JdbcVaultShareSnapshotRepository implements IVaultShareSnapshotRepository {
    private final DataSource dataSource;

    public JdbcVaultShareSnapshotRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<VaultShareSnapshot> findByVaultId(int vaultId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT vault_id, member_id, percent, created_at FROM vault_share_snapshots "
                             + "WHERE vault_id = ? ORDER BY member_id")) {
            statement.setInt(1, vaultId);
            try (ResultSet result = statement.executeQuery()) {
                List<VaultShareSnapshot> snapshots = new ArrayList<>();
                while (result.next()) {
                    snapshots.add(new VaultShareSnapshot(result.getInt("vault_id"), result.getInt("member_id"),
                            result.getBigDecimal("percent"), result.getTimestamp("created_at").toLocalDateTime()));
                }
                return snapshots;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal membaca snapshot porsi kapsul", exception);
        }
    }

    @Override
    public void replaceForVault(int vaultId, List<VaultShareSnapshot> snapshots) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM vault_share_snapshots WHERE vault_id = ?");
                 PreparedStatement insert = connection.prepareStatement(
                         "INSERT INTO vault_share_snapshots (vault_id, member_id, percent, created_at) "
                                 + "VALUES (?, ?, ?, ?)")) {
                delete.setInt(1, vaultId);
                delete.executeUpdate();
                for (VaultShareSnapshot snapshot : snapshots) {
                    if (snapshot.vaultId() != vaultId) {
                        throw new IllegalArgumentException("Snapshot harus merujuk ke kapsul yang sama");
                    }
                    insert.setInt(1, snapshot.vaultId());
                    insert.setInt(2, snapshot.memberId());
                    insert.setBigDecimal(3, snapshot.percent());
                    insert.setTimestamp(4, Timestamp.valueOf(snapshot.createdAt()));
                    insert.addBatch();
                }
                insert.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menyimpan snapshot porsi kapsul", exception);
        }
    }

    @Override
    public void deleteByVaultId(int vaultId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM vault_share_snapshots WHERE vault_id = ?")) {
            statement.setInt(1, vaultId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menghapus snapshot porsi kapsul", exception);
        }
    }
}
