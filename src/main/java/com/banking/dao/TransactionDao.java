package com.banking.dao;

import com.banking.enums.TransactionType;
import com.banking.model.Transaction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data access for the {@code transactions} table.
 *
 * Every method takes the {@link Connection} to use, so the service layer
 * can record a transaction in the same database transaction that
 * changes the balances.
 */
public class TransactionDao {

    private static final String COLUMNS =
            "transaction_id, source_account_id, target_account_id, "
            + "amount, type, description, created_at";

    public Transaction insert(Connection conn, Transaction tx)
            throws SQLException {
        String sql = "INSERT INTO transactions "
                + "(source_account_id, target_account_id, amount, type, description) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {
            setNullableLong(ps, 1, tx.getSourceAccountId());
            setNullableLong(ps, 2, tx.getTargetAccountId());
            ps.setBigDecimal(3, tx.getAmount());
            ps.setString(4, tx.getType().name());
            ps.setString(5, tx.getDescription());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    tx.setTransactionId(keys.getLong(1));
                }
            }
        }
        return tx;
    }

    public Optional<Transaction> findById(Connection conn, long transactionId)
            throws SQLException {
        String sql = "SELECT " + COLUMNS
                + " FROM transactions WHERE transaction_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, transactionId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    /** All transactions where the account is source or target, newest first. */
    public List<Transaction> findByAccountId(Connection conn, long accountId)
            throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM transactions "
                + "WHERE source_account_id = ? OR target_account_id = ? "
                + "ORDER BY created_at DESC, transaction_id DESC";
        List<Transaction> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            ps.setLong(2, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
        }
        return result;
    }

    private static void setNullableLong(PreparedStatement ps, int index,
                                        Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, value);
        }
    }

    private Transaction mapRow(ResultSet rs) throws SQLException {
        return new Transaction(
                rs.getLong("transaction_id"),
                rs.getObject("source_account_id", Long.class),
                rs.getObject("target_account_id", Long.class),
                rs.getBigDecimal("amount"),
                TransactionType.valueOf(rs.getString("type")),
                rs.getString("description"),
                rs.getObject("created_at", LocalDateTime.class));
    }
}
