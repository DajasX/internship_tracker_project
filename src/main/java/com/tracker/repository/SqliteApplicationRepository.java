package com.tracker.repository;

import com.tracker.model.Application;
import com.tracker.model.Status;
import com.tracker.model.StatusChange;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class SqliteApplicationRepository implements ApplicationRepository {
    private final Connection connection;

    public SqliteApplicationRepository(Connection connection) throws SQLException {
        this.connection = connection;
        Database.initSchema(connection);
    }

    @Override
    public Application save(Application a) {
        String sql = """
                INSERT INTO applications (company, position, url, status, applied_date, notes, created_at, updated_at,
                                          requirements)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, a.getCompany());
            ps.setString(2, a.getPosition());
            ps.setString(3, a.getUrl());
            ps.setString(4, a.getStatus().name());
            ps.setString(5, a.getAppliedDate() == null ? null : a.getAppliedDate().toString());
            ps.setString(6, a.getNotes());
            ps.setString(7, a.getCreatedAt().toString());
            ps.setString(8, a.getUpdatedAt().toString());
            ps.setString(9, a.getRequirements());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    a.setId(keys.getLong(1));
                }
            }
            return a;
        } catch (SQLException e) {
            throw new RepositoryException("Failed to save application", e);
        }
    }

    @Override
    public void update(Application a) {
        String sql = """
                UPDATE applications
                SET company = ?, position = ?, url = ?, status = ?, applied_date = ?, notes = ?, updated_at = ?,
                    requirements = ?
                WHERE id = ?""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, a.getCompany());
            ps.setString(2, a.getPosition());
            ps.setString(3, a.getUrl());
            ps.setString(4, a.getStatus().name());
            ps.setString(5, a.getAppliedDate() == null ? null : a.getAppliedDate().toString());
            ps.setString(6, a.getNotes());
            ps.setString(7, a.getUpdatedAt().toString());
            ps.setString(8, a.getRequirements());
            ps.setLong(9, a.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RepositoryException("Failed to update application", e);
        }
    }

    @Override
    public Optional<Application> findById(long id) {
        List<Application> list = query("SELECT * FROM applications WHERE id = ?", id);
        return list.stream().findFirst();
    }

    @Override
    public List<Application> findAll() {
        return query("SELECT * FROM applications ORDER BY id");
    }

    @Override
    public List<Application> findByStatus(Status status) {
        return query("SELECT * FROM applications WHERE status = ? ORDER BY id", status.name());
    }

    @Override
    public List<Application> findByCompany(String query) {
        // Filtering is done in Java on purpose: SQLite's LIKE and lower() ignore case
        // only for ASCII letters, so a search for "zÜrich" would not find "zürich".
        String needle = query.toLowerCase(Locale.ROOT);
        return findAll().stream()
                .filter(a -> a.getCompany().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    @Override
    public boolean delete(long id) {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM applications WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RepositoryException("Failed to delete application", e);
        }
    }

    @Override
    public void addStatusChange(StatusChange c) {
        String sql = """
                INSERT INTO status_history (application_id, from_status, to_status, changed_at, comment)
                VALUES (?, ?, ?, ?, ?)""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, c.applicationId());
            ps.setString(2, c.fromStatus() == null ? null : c.fromStatus().name());
            ps.setString(3, c.toStatus().name());
            ps.setString(4, c.changedAt().toString());
            ps.setString(5, c.comment());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RepositoryException("Failed to save status history", e);
        }
    }

    @Override
    public List<StatusChange> findHistory(long applicationId) {
        return queryHistory("SELECT * FROM status_history WHERE application_id = ? ORDER BY changed_at, id",
                applicationId);
    }

    @Override
    public List<StatusChange> findAllHistory() {
        return queryHistory("SELECT * FROM status_history ORDER BY changed_at, id");
    }

    // ---------- helpers ----------

    private List<Application> query(String sql, Object... params) {
        try (PreparedStatement ps = prepare(sql, params); ResultSet rs = ps.executeQuery()) {
            List<Application> result = new ArrayList<>();
            while (rs.next()) {
                result.add(mapApplication(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new RepositoryException("Failed to read applications", e);
        }
    }

    private List<StatusChange> queryHistory(String sql, Object... params) {
        try (PreparedStatement ps = prepare(sql, params); ResultSet rs = ps.executeQuery()) {
            List<StatusChange> result = new ArrayList<>();
            while (rs.next()) {
                String from = rs.getString("from_status");
                result.add(new StatusChange(
                        rs.getLong("id"),
                        rs.getLong("application_id"),
                        from == null ? null : Status.valueOf(from),
                        Status.valueOf(rs.getString("to_status")),
                        LocalDateTime.parse(rs.getString("changed_at")),
                        rs.getString("comment")));
            }
            return result;
        } catch (SQLException e) {
            throw new RepositoryException("Failed to read status history", e);
        }
    }

    private PreparedStatement prepare(String sql, Object... params) throws SQLException {
        PreparedStatement ps = connection.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
        return ps;
    }

    private Application mapApplication(ResultSet rs) throws SQLException {
        Application a = new Application();
        a.setId(rs.getLong("id"));
        a.setCompany(rs.getString("company"));
        a.setPosition(rs.getString("position"));
        a.setUrl(rs.getString("url"));
        a.setStatus(Status.valueOf(rs.getString("status")));
        String applied = rs.getString("applied_date");
        a.setAppliedDate(applied == null ? null : LocalDate.parse(applied));
        a.setNotes(rs.getString("notes"));
        a.setRequirements(rs.getString("requirements"));
        a.setCreatedAt(LocalDateTime.parse(rs.getString("created_at")));
        a.setUpdatedAt(LocalDateTime.parse(rs.getString("updated_at")));
        return a;
    }
}
