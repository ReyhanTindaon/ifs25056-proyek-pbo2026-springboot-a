package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.repository.IVaultMessageRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public class JdbcVaultMessageRepository implements IVaultMessageRepository {
    private static final String COLUMNS = "id, vault_id, recipient_member_id, title, encrypted_body, created_at";
    private final DataSource dataSource;

    public JdbcVaultMessageRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<VaultMessage> findAll() {
        return query("SELECT " + COLUMNS + " FROM vault_messages ORDER BY created_at, id", null);
    }

    @Override
    public Optional<VaultMessage> findById(Integer id) {
        return query("SELECT " + COLUMNS + " FROM vault_messages WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public List<VaultMessage> findByVaultId(int vaultId) {
        return query("SELECT " + COLUMNS + " FROM vault_messages WHERE vault_id = ? ORDER BY created_at, id",
                vaultId);
    }

    @Override
    public List<VaultMessage> findBy(Predicate<VaultMessage> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    @Override
    public VaultMessage save(VaultMessage message) {
        return saveNew(message);
    }

    @Override
    public VaultMessage saveNew(VaultMessage message) {
        String sql = "INSERT INTO vault_messages (vault_id, recipient_member_id, title, encrypted_body, created_at) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, message.getVaultId());
            setNullableInt(statement, 2, message.getRecipientMemberId());
            statement.setString(3, message.getTitle());
            statement.setString(4, message.getEncryptedBody());
            statement.setTimestamp(5, Timestamp.valueOf(message.getCreatedAt()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new IllegalStateException("Database tidak mengembalikan ID pesan baru");
                }
                return findById(keys.getInt(1)).orElseThrow(
                        () -> new IllegalStateException("Database tidak dapat membaca pesan baru"));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menyimpan pesan kapsul", exception);
        }
    }

    @Override
    public void update(VaultMessage message) {
        String sql = "UPDATE vault_messages SET recipient_member_id = ?, title = ?, encrypted_body = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            setNullableInt(statement, 1, message.getRecipientMemberId());
            statement.setString(2, message.getTitle());
            statement.setString(3, message.getEncryptedBody());
            statement.setInt(4, message.getId());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal memperbarui pesan kapsul", exception);
        }
    }

    @Override
    public boolean deleteById(Integer id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM vault_messages WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal menghapus pesan kapsul", exception);
        }
    }

    private List<VaultMessage> query(String sql, Integer vaultIdOrId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (vaultIdOrId != null) {
                statement.setInt(1, vaultIdOrId);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<VaultMessage> messages = new ArrayList<>();
                while (result.next()) {
                    int recipientId = result.getInt("recipient_member_id");
                    Integer recipient = result.wasNull() ? null : recipientId;
                    messages.add(new VaultMessage(result.getInt("id"), result.getInt("vault_id"), recipient,
                            result.getString("title"), result.getString("encrypted_body"),
                            result.getTimestamp("created_at").toLocalDateTime()));
                }
                return messages;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Gagal membaca pesan kapsul", exception);
        }
    }

    private static void setNullableInt(PreparedStatement statement, int index, Integer value) throws SQLException {
        if (value == null) {
            statement.setNull(index, java.sql.Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }
}
