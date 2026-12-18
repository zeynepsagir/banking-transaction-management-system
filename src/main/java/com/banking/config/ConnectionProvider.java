package com.banking.config;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Source of database connections. Services depend on this interface
 * instead of {@link DatabaseConfig} directly, so tests can supply their
 * own connections (for example to a separate test database).
 */
@FunctionalInterface
public interface ConnectionProvider {

    Connection getConnection() throws SQLException;

    /** The default provider, backed by {@link DatabaseConfig}. */
    static ConnectionProvider fromConfig() {
        return DatabaseConfig::getConnection;
    }
}
