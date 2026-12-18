package com.banking.config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Provides JDBC connections to the banking database.
 *
 * Settings are read from {@code db.properties} on the classpath
 * (see {@code db.properties.example}). Environment variables
 * DB_URL, DB_USER and DB_PASSWORD override the file, so credentials
 * never need to be committed.
 */
public final class DatabaseConfig {

    private static final String PROPERTIES_FILE = "db.properties";

    private static final String url;
    private static final String user;
    private static final String password;

    static {
        Properties props = loadProperties();
        url = resolve("DB_URL", props, "db.url");
        user = resolve("DB_USER", props, "db.user");
        password = resolve("DB_PASSWORD", props, "db.password");

        if (url == null || user == null) {
            throw new IllegalStateException(
                    "Database settings missing: provide db.url and db.user in "
                    + PROPERTIES_FILE + " or set DB_URL and DB_USER.");
        }
    }

    private DatabaseConfig() {
    }

    /**
     * Opens a new connection. The caller is responsible for closing it,
     * preferably with try-with-resources.
     */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user,
                password == null ? "" : password);
    }

    private static Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream in = DatabaseConfig.class.getClassLoader()
                .getResourceAsStream(PROPERTIES_FILE)) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Could not read " + PROPERTIES_FILE, e);
        }
        return props;
    }

    private static String resolve(String envName, Properties props,
                                  String propName) {
        String fromEnv = System.getenv(envName);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv;
        }
        return props.getProperty(propName);
    }
}
