package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.Role;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;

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

public class JdbcUserRepository implements IUserRepository {
    private static final String SELECT = "SELECT id, username, password_hash, full_name, role, photo_path FROM users";

    private final DataSource dataSource;

    public JdbcUserRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<User> findAll() {
        return query(SELECT + " ORDER BY id", null);
    }

    @Override
    public Optional<User> findById(Integer id) {
        return query(SELECT + " WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return query(SELECT + " WHERE LOWER(username) = LOWER(?)", username).stream().findFirst();
    }

    @Override
    public User save(User entity) {
        return saveNew(entity.getUsername(), entity.getPasswordHash(), entity.getFullName(), entity.getRole());
    }

    @Override
    public User saveNew(String username, String passwordHash, String fullName, Role role) {
        String sql = "INSERT INTO users (username, password_hash, full_name, role) VALUES (?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            statement.setString(3, fullName);
            statement.setString(4, role.name());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new IllegalStateException("Database tidak mengembalikan ID pengguna baru");
                }
                return new User(keys.getInt(1), username, passwordHash, fullName, role, null);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan pengguna", ex);
        }
    }

    @Override
    public boolean deleteById(Integer id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM users WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus pengguna", ex);
        }
    }

    @Override
    public void update(User entity) {
        String sql = "UPDATE users SET password_hash = ?, full_name = ?, photo_path = ?, role = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, entity.getPasswordHash());
            statement.setString(2, entity.getFullName());
            statement.setString(3, entity.getPhotoPath());
            statement.setString(4, entity.getRole().name());
            statement.setInt(5, entity.getId());
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal memperbarui pengguna", ex);
        }
    }

    @Override
    public List<User> findBy(Predicate<User> predicate) {
        return findAll().stream().filter(predicate).toList();
    }

    private List<User> query(String sql, Object parameter) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (parameter instanceof Integer number) {
                statement.setInt(1, number);
            } else if (parameter != null) {
                statement.setString(1, parameter.toString());
            }
            try (ResultSet result = statement.executeQuery()) {
                List<User> users = new ArrayList<>();
                while (result.next()) {
                    users.add(new User(result.getInt("id"), result.getString("username"),
                            result.getString("password_hash"), result.getString("full_name"),
                            Role.valueOf(result.getString("role")), result.getString("photo_path")));
                }
                return users;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membaca pengguna", ex);
        }
    }
}
