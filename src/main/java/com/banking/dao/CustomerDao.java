package com.banking.dao;

import com.banking.model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data access for the {@code customers} table.
 *
 * Every method takes the {@link Connection} to use, so the service layer
 * can run several DAO calls inside one database transaction.
 */
public class CustomerDao {

    private static final String COLUMNS =
            "customer_id, full_name, email, created_at";

    public Customer insert(Connection conn, Customer customer)
            throws SQLException {
        String sql = "INSERT INTO customers (full_name, email) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, customer.getFullName());
            ps.setString(2, customer.getEmail());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    customer.setCustomerId(keys.getLong(1));
                }
            }
        }
        return customer;
    }

    public Optional<Customer> findById(Connection conn, long customerId)
            throws SQLException {
        String sql = "SELECT " + COLUMNS
                + " FROM customers WHERE customer_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    public Optional<Customer> findByEmail(Connection conn, String email)
            throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM customers WHERE email = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    public List<Customer> findAll(Connection conn) throws SQLException {
        String sql = "SELECT " + COLUMNS
                + " FROM customers ORDER BY customer_id";
        List<Customer> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapRow(rs));
            }
        }
        return result;
    }

    private Customer mapRow(ResultSet rs) throws SQLException {
        return new Customer(
                rs.getLong("customer_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getObject("created_at", LocalDateTime.class));
    }
}
