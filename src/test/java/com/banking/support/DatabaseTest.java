package com.banking.support;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base class for integration tests: skips them when MySQL is not
 * reachable and gives every test empty tables.
 */
public abstract class DatabaseTest {

    @BeforeAll
    static void requireDatabase() {
        assumeTrue(TestDatabase.isAvailable(), "MySQL test database not available");
    }

    @BeforeEach
    void cleanTables() throws SQLException {
        TestDatabase.reset();
    }
}
