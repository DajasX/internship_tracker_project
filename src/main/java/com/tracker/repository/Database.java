package com.tracker.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** SQLite connection and table creation. */
public class Database {
    private final String url;

    /** @param path database file path, e.g. "tracker.db"; ":memory:" for tests */
    public Database(String path) {
        this.url = "jdbc:sqlite:" + path;
    }

    public Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection(url);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    public static void initSchema(Connection connection) throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS applications (
                        id           INTEGER PRIMARY KEY AUTOINCREMENT,
                        company      TEXT NOT NULL,
                        position     TEXT NOT NULL,
                        url          TEXT,
                        status       TEXT NOT NULL,
                        applied_date TEXT,
                        notes        TEXT,
                        created_at   TEXT NOT NULL,
                        updated_at   TEXT NOT NULL,
                        requirements TEXT
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS status_history (
                        id             INTEGER PRIMARY KEY AUTOINCREMENT,
                        application_id INTEGER NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
                        from_status    TEXT,
                        to_status      TEXT NOT NULL,
                        changed_at     TEXT NOT NULL,
                        comment        TEXT
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS interviews (
                        id             INTEGER PRIMARY KEY AUTOINCREMENT,
                        application_id INTEGER NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
                        scheduled_at   TEXT NOT NULL,
                        type           TEXT NOT NULL,
                        link           TEXT,
                        notes          TEXT
                    )""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS skills (
                        id   INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL
                    )""");
            // Databases created by older versions don't have this column yet
            if (!hasColumn(connection, "applications", "requirements")) {
                st.execute("ALTER TABLE applications ADD COLUMN requirements TEXT");
            }
            st.execute("CREATE INDEX IF NOT EXISTS idx_interviews_app ON interviews(application_id)");
            st.execute("CREATE INDEX IF NOT EXISTS idx_history_app ON status_history(application_id)");
        }
    }

    private static boolean hasColumn(Connection connection, String table, String column) throws SQLException {
        try (ResultSet rs = connection.getMetaData().getColumns(null, null, table, column)) {
            return rs.next();
        }
    }
}
