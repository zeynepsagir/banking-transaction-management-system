package com.banking.dao;

import com.banking.enums.AccountStatus;
import com.banking.enums.AccountType;
import com.banking.model.Account;

import java.math.BigDecimal;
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
 * Data access for the {@code accounts} table.
 *
 * Every method takes the {@link Connection} to use, so the service layer
 * can run several DAO calls inside one database transaction.
 */
public class AccountDao {

    private static final String COLUMNS =
            "account_id, customer_id, account_number, account_type, "
            + "balance, status, created_at";

    public Account insert(Connection conn, Account account)
            throws SQLException {
        String sql = "INSERT INTO accounts "
                + "(customer_id, account_number, account_type, balance, status) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, account.getCustomerId());
            ps.setString(2, account.getAccountNumber());
            ps.setString(3, account.getAccountType().name());
            ps.setBigDecimal(4, account.getBalance() == null
                    ? BigDecimal.ZERO : account.getBalance());
            ps.setString(5, account.getStatus() == null
                    ? AccountStatus.ACTIVE.name() : account.getStatus().name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    account.setAccountId(keys.getLong(1));
                }
            }
        }
        return account;
    }

    public Optional<Account> findById(Connection conn, long accountId)
            throws SQLException {
        return findOne(conn, "SELECT " + COLUMNS
                + " FROM accounts WHERE account_id = ?", accountId);
    }

    /**
     * Reads the account and locks its row until the current transaction
     * ends. Use this before changing a balance so that two concurrent
     * operations cannot both read the old balance.
     * Requires auto-commit to be off.
     */
    public Optional<Account> findByIdForUpdate(Connection conn, long accountId)
            throws SQLException {
        return findOne(conn, "SELECT " + COLUMNS
                + " FROM accounts WHERE account_id = ? FOR UPDATE", accountId);
    }

    public Optional<Account> findByAccountNumber(Connection conn,
                                                 String accountNumber)
            throws SQLException {
        String sql = "SELECT " + COLUMNS
                + " FROM accounts WHERE account_number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    public List<Account> findByCustomerId(Connection conn, long customerId)
            throws SQLException {
        String sql = "SELECT " + COLUMNS
                + " FROM accounts WHERE customer_id = ? ORDER BY account_id";
        List<Account> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
        }
        return result;
    }

    /** @return true if a row was updated */
    public boolean updateBalance(Connection conn, long accountId,
                                 BigDecimal newBalance) throws SQLException {
        String sql = "UPDATE accounts SET balance = ? WHERE account_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, newBalance);
            ps.setLong(2, accountId);
            return ps.executeUpdate() == 1;
        }
    }

    /** @return true if a row was updated */
    public boolean updateStatus(Connection conn, long accountId,
                                AccountStatus status) throws SQLException {
        String sql = "UPDATE accounts SET status = ? WHERE account_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, accountId);
            return ps.executeUpdate() == 1;
        }
    }

    private Optional<Account> findOne(Connection conn, String sql, long id)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    private Account mapRow(ResultSet rs) throws SQLException {
        return new Account(
                rs.getLong("account_id"),
                rs.getLong("customer_id"),
                rs.getString("account_number"),
                AccountType.valueOf(rs.getString("account_type")),
                rs.getBigDecimal("balance"),
                AccountStatus.valueOf(rs.getString("status")),
                rs.getObject("created_at", LocalDateTime.class));
    }
}
