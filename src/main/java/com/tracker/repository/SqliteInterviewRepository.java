package com.tracker.repository;

import com.tracker.model.Interview;
import com.tracker.model.InterviewType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SqliteInterviewRepository implements InterviewRepository {
    private final Connection connection;

    public SqliteInterviewRepository(Connection connection) throws SQLException {
        this.connection = connection;
        Database.initSchema(connection);
    }

    @Override
    public Interview save(Interview i) {
        String sql = """
                INSERT INTO interviews (application_id, scheduled_at, type, link, notes)
                VALUES (?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, i.applicationId());
            ps.setString(2, i.scheduledAt().toString());
            ps.setString(3, i.type().name());
            ps.setString(4, i.link());
            ps.setString(5, i.notes());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Interview(keys.getLong(1), i.applicationId(), i.scheduledAt(), i.type(),
                        i.link(), i.notes());
            }
        } catch (SQLException e) {
            throw new RepositoryException("Failed to save interview", e);
        }
    }

    @Override
    public List<Interview> findByApplication(long applicationId) {
        return query("SELECT * FROM interviews WHERE application_id = ? ORDER BY scheduled_at, id", applicationId);
    }

    @Override
    public List<Interview> findFrom(LocalDateTime from) {
        // ISO dates are stored as text, so comparing them as text gives chronological order
        return query("SELECT * FROM interviews WHERE scheduled_at >= ? ORDER BY scheduled_at, id", from.toString());
    }

    @Override
    public boolean delete(long id) {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM interviews WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RepositoryException("Failed to delete interview", e);
        }
    }

    private List<Interview> query(String sql, Object param) {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                List<Interview> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(new Interview(
                            rs.getLong("id"),
                            rs.getLong("application_id"),
                            LocalDateTime.parse(rs.getString("scheduled_at")),
                            InterviewType.valueOf(rs.getString("type")),
                            rs.getString("link"),
                            rs.getString("notes")));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new RepositoryException("Failed to read interviews", e);
        }
    }
}
