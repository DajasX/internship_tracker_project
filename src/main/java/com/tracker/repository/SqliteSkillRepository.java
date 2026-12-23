package com.tracker.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class SqliteSkillRepository implements SkillRepository {
    private final Connection connection;

    public SqliteSkillRepository(Connection connection) throws SQLException {
        this.connection = connection;
        Database.initSchema(connection);
    }

    @Override
    public List<String> findAll() {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT name FROM skills ORDER BY id")) {
            List<String> result = new ArrayList<>();
            while (rs.next()) {
                result.add(rs.getString("name"));
            }
            return result;
        } catch (SQLException e) {
            throw new RepositoryException("Failed to read skills", e);
        }
    }

    /** Runs as one transaction: if saving fails halfway, the old list stays. */
    @Override
    public void replaceAll(List<String> skills) {
        try {
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement();
                 PreparedStatement ps = connection.prepareStatement("INSERT INTO skills (name) VALUES (?)")) {
                st.executeUpdate("DELETE FROM skills");
                for (String skill : skills) {
                    ps.setString(1, skill);
                    ps.executeUpdate();
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new RepositoryException("Failed to save skills", e);
        }
    }
}
