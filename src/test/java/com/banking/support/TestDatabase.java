package com.banking.support;

import com.banking.config.ConnectionProvider;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Creates a separate MySQL database for integration tests from
 * database/schema.sql, so tests never touch banking_db.
 *
 * Connection settings (defaults in brackets):
 *   TEST_DB_HOST_URL  [jdbc:mysql://localhost:3306/]
 *   TEST_DB_USER      [root]
 *   TEST_DB_PASSWORD  []
 *
 * If the server cannot be reached, {@link #isAvailable()} returns false
 * and the integration tests are skipped instead of failing.
 */
public final class TestDatabase {

    public static final String NAME = "banking_test_db";

    private static final String HOST_URL =
            env("TEST_DB_HOST_URL", "jdbc:mysql://localhost:3306/");
    private static final String USER = env("TEST_DB_USER", "root");
    private static final String PASSWORD = env("TEST_DB_PASSWORD", "");

    private static Boolean available;

    private TestDatabase() {
    }

    /** Creates the test database once per test run; false if MySQL is unreachable. */
    public static synchronized boolean isAvailable() {
        if (available == null) {
            try {
                createSchema();
                available = true;
            } catch (SQLException e) {
                System.err.println("Skipping integration tests, MySQL not available: "
                        + e.getMessage());
                available = false;
            }
        }
        return available;
    }

    public static ConnectionProvider provider() {
        return () -> DriverManager.getConnection(HOST_URL + NAME, USER, PASSWORD);
    }

    /** Empties all tables and resets auto-increment ids. */
    public static void reset() throws SQLException {
        try (Connection conn = provider().getConnection();
             Statement st = conn.createStatement()) {
            st.execute("SET FOREIGN_KEY_CHECKS = 0");
            st.execute("TRUNCATE TABLE transactions");
            st.execute("TRUNCATE TABLE accounts");
            st.execute("TRUNCATE TABLE customers");
            st.execute("SET FOREIGN_KEY_CHECKS = 1");
        }
    }

    /** Runs an UPDATE/INSERT directly, to set up states the services forbid. */
    public static void execute(String sql, Object... params) throws SQLException {
        try (Connection conn = provider().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }

    public static long count(String sql, Object... params) throws SQLException {
        try (Connection conn = provider().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    public static BigDecimal balanceOf(long accountId) throws SQLException {
        try (Connection conn = provider().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT balance FROM accounts WHERE account_id = ?")) {
            ps.setLong(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    private static void createSchema() throws SQLException {
        String schema;
        try {
            schema = Files.readString(Path.of("database", "schema.sql"))
                    .replace("banking_db", NAME);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read database/schema.sql", e);
        }
        try (Connection conn = DriverManager.getConnection(
                HOST_URL + "?allowMultiQueries=true", USER, PASSWORD);
             Statement st = conn.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS " + NAME);
            st.execute(schema);
        }
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
