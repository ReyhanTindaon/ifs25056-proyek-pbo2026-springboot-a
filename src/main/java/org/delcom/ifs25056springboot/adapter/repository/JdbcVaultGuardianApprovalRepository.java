package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultGuardianApproval;
import org.delcom.ifs25056springboot.domain.repository.IVaultGuardianApprovalRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcVaultGuardianApprovalRepository implements IVaultGuardianApprovalRepository {
    private final DataSource dataSource;

    public JdbcVaultGuardianApprovalRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<VaultGuardianApproval> findByVaultId(int vaultId) {
        String sql = "SELECT vault_id, member_id, created_at FROM vault_guardian_approvals "
                + "WHERE vault_id = ? ORDER BY created_at, member_id";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, vaultId);
            try (ResultSet result = statement.executeQuery()) {
                List<VaultGuardianApproval> approvals = new ArrayList<>();
                while (result.next()) {
                    approvals.add(map(result));
                }
                return approvals;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal membaca persetujuan wali", exception);
        }
    }

    @Override
    public Optional<VaultGuardianApproval> findByVaultAndMember(int vaultId, int memberId) {
        String sql = "SELECT vault_id, member_id, created_at FROM vault_guardian_approvals "
                + "WHERE vault_id = ? AND member_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, vaultId);
            statement.setInt(2, memberId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal membaca persetujuan wali", exception);
        }
    }

    @Override
    public VaultGuardianApproval saveNew(VaultGuardianApproval approval) {
        String sql = "INSERT INTO vault_guardian_approvals (vault_id, member_id, created_at) VALUES (?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, approval.vaultId());
            statement.setInt(2, approval.memberId());
            statement.setTimestamp(3, Timestamp.valueOf(approval.createdAt()));
            statement.executeUpdate();
            return approval;
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menyimpan persetujuan wali", exception);
        }
    }

    @Override
    public void deleteByVaultId(int vaultId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM vault_guardian_approvals WHERE vault_id = ?")) {
            statement.setInt(1, vaultId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menghapus persetujuan wali", exception);
        }
    }

    private static VaultGuardianApproval map(ResultSet result) throws SQLException {
        return new VaultGuardianApproval(result.getInt("vault_id"), result.getInt("member_id"),
                result.getTimestamp("created_at").toLocalDateTime());
    }
}
