package com.banking.service;

import com.banking.config.ConnectionProvider;
import com.banking.exception.DataAccessException;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Runs a unit of work inside one database transaction:
 * commits if it finishes, rolls back if it throws anything.
 */
public class TransactionTemplate {

    @FunctionalInterface
    public interface Work<T> {
        T execute(Connection conn) throws SQLException;
    }

    private final ConnectionProvider connectionProvider;

    public TransactionTemplate(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    /** Runs {@code work} in a transaction and returns its result. */
    public <T> T inTransaction(Work<T> work) {
        try (Connection conn = connectionProvider.getConnection()) {
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(conn, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Database error: " + e.getMessage(), e);
        }
    }

    /** Runs read-only {@code work} with auto-commit on. */
    public <T> T readOnly(Work<T> work) {
        try (Connection conn = connectionProvider.getConnection()) {
            return work.execute(conn);
        } catch (SQLException e) {
            throw new DataAccessException("Database error: " + e.getMessage(), e);
        }
    }

    private static void rollbackQuietly(Connection conn, Exception original) {
        try {
            conn.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }
}
