package com.banking;

import com.banking.config.ConnectionProvider;
import com.banking.service.AccountService;
import com.banking.service.CustomerService;
import com.banking.service.TransactionService;
import com.banking.ui.ConsoleInput;
import com.banking.ui.ConsoleMenu;

import java.sql.Connection;
import java.sql.SQLException;

public class Main {

    public static void main(String[] args) {
        ConnectionProvider connections = ConnectionProvider.fromConfig();

        if (!canConnect(connections)) {
            System.exit(1);
        }

        new ConsoleMenu(
                new CustomerService(connections),
                new AccountService(connections),
                new TransactionService(connections),
                new ConsoleInput(),
                System.out
        ).run();
    }

    /** Checks the database once at startup and explains what to fix. */
    private static boolean canConnect(ConnectionProvider connections) {
        try (Connection ignored = connections.getConnection()) {
            return true;
        } catch (ExceptionInInitializerError e) {
            System.err.println("Configuration error: " + e.getCause().getMessage());
        } catch (SQLException e) {
            System.err.println("Cannot connect to the database: " + e.getMessage());
        }
        System.err.println("Copy src/main/resources/db.properties.example to "
                + "db.properties and fill in your settings, or set "
                + "DB_URL, DB_USER and DB_PASSWORD. "
                + "Create the tables with database/schema.sql.");
        return false;
    }
}
