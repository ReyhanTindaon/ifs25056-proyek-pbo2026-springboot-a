package org.delcom.ifs25056springboot.adapter.repository;

import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.delcom.ifs25056springboot.domain.repository.IContributionReviewRepository;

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

public class JdbcContributionReviewRepository implements IContributionReviewRepository {
    private static final String COLUMNS = "id, contribution_id, reviewer_member_id, decision, note, created_at";
    private final DataSource dataSource;

    public JdbcContributionReviewRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override public List<ContributionReview> findAll() {
        return query("SELECT " + COLUMNS + " FROM contribution_reviews ORDER BY created_at, id", null, false);
    }
    @Override public Optional<ContributionReview> findById(Integer id) {
        return query("SELECT " + COLUMNS + " FROM contribution_reviews WHERE id = ?", id, false)
                .stream().findFirst();
    }
    @Override public List<ContributionReview> findByContributionId(int contributionId) {
        return query("SELECT " + COLUMNS + " FROM contribution_reviews WHERE contribution_id = ? "
                + "ORDER BY created_at, id", contributionId, false);
    }
    @Override public Optional<ContributionReview> findByContributionAndReviewer(int contributionId,
                                                                               int reviewerMemberId) {
        String sql = "SELECT " + COLUMNS + " FROM contribution_reviews WHERE contribution_id = ? "
                + "AND reviewer_member_id = ?";
        return query(sql, contributionId, true, reviewerMemberId).stream().findFirst();
    }
    @Override public List<ContributionReview> findBy(Predicate<ContributionReview> predicate) {
        return findAll().stream().filter(predicate).toList();
    }
    @Override public ContributionReview save(ContributionReview review) { return saveNew(review); }

    @Override
    public ContributionReview saveNew(ContributionReview review) {
        String sql = "INSERT INTO contribution_reviews (contribution_id, reviewer_member_id, decision, note, created_at) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, review.getContributionId());
            statement.setInt(2, review.getReviewerMemberId());
            statement.setString(3, review.getDecision().name());
            statement.setString(4, review.getNote());
            statement.setTimestamp(5, Timestamp.valueOf(review.getCreatedAt()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new IllegalStateException("Database tidak mengembalikan ID review baru");
                }
                return findById(keys.getInt(1)).orElseThrow(
                        () -> new IllegalStateException("Database tidak dapat membaca review baru"));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menyimpan review kontribusi", ex);
        }
    }

    @Override public void update(ContributionReview review) {
        throw new UnsupportedOperationException("Jejak review bersifat tetap");
    }

    @Override
    public boolean deleteById(Integer id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM contribution_reviews WHERE id = ?")) {
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus review kontribusi", ex);
        }
    }

    @Override
    public void deleteByContributionId(int contributionId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM contribution_reviews WHERE contribution_id = ?")) {
            statement.setInt(1, contributionId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal menghapus review kontribusi", ex);
        }
    }

    private List<ContributionReview> query(String sql, Integer first, boolean twoParameters, Integer... second) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (first != null) {
                statement.setInt(1, first);
            }
            if (twoParameters) {
                statement.setInt(2, second[0]);
            }
            try (ResultSet result = statement.executeQuery()) {
                List<ContributionReview> reviews = new ArrayList<>();
                while (result.next()) {
                    reviews.add(new ContributionReview(result.getInt("id"), result.getInt("contribution_id"),
                            result.getInt("reviewer_member_id"), ReviewDecision.valueOf(result.getString("decision")),
                            result.getString("note"), result.getTimestamp("created_at").toLocalDateTime()));
                }
                return reviews;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Gagal membaca review kontribusi", ex);
        }
    }
}
