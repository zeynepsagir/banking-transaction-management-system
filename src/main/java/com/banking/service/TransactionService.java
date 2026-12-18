package com.banking.service;

import com.banking.config.ConnectionProvider;
import com.banking.dao.AccountDao;
import com.banking.dao.TransactionDao;
import com.banking.enums.AccountStatus;
import com.banking.enums.TransactionType;
import com.banking.exception.AccountNotActiveException;
import com.banking.exception.AccountNotFoundException;
import com.banking.exception.InsufficientFundsException;
import com.banking.exception.InvalidTransactionException;
import com.banking.model.Account;
import com.banking.model.Transaction;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Deposits, withdrawals and transfers.
 *
 * Every operation runs in one database transaction: the balance change
 * and the transaction record are saved together or not at all.
 * Account rows are locked with SELECT ... FOR UPDATE before their
 * balance is read, so concurrent operations cannot lose an update.
 */
public class TransactionService {

    /** DECIMAL(15,2) holds at most 13 digits before the decimal point. */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999.99");

    private final TransactionTemplate tx;
    private final AccountDao accountDao;
    private final TransactionDao transactionDao;

    public TransactionService(ConnectionProvider connectionProvider) {
        this(new TransactionTemplate(connectionProvider),
                new AccountDao(), new TransactionDao());
    }

    public TransactionService(TransactionTemplate tx, AccountDao accountDao,
                              TransactionDao transactionDao) {
        this.tx = tx;
        this.accountDao = accountDao;
        this.transactionDao = transactionDao;
    }

    public Transaction deposit(long accountId, BigDecimal amount,
                               String description) {
        BigDecimal value = validateAmount(amount);

        return tx.inTransaction(conn -> {
            Account account = lockActiveAccount(conn, accountId);
            BigDecimal newBalance = account.getBalance().add(value);
            if (newBalance.compareTo(MAX_AMOUNT) > 0) {
                throw new InvalidTransactionException(
                        "Deposit would exceed the maximum balance");
            }
            accountDao.updateBalance(conn, accountId, newBalance);

            return transactionDao.insert(conn, new Transaction(
                    null, accountId, value, TransactionType.DEPOSIT,
                    description));
        });
    }

    public Transaction withdraw(long accountId, BigDecimal amount,
                                String description) {
        BigDecimal value = validateAmount(amount);

        return tx.inTransaction(conn -> {
            Account account = lockActiveAccount(conn, accountId);
            debit(conn, account, value);

            return transactionDao.insert(conn, new Transaction(
                    accountId, null, value, TransactionType.WITHDRAWAL,
                    description));
        });
    }

    public Transaction transfer(long sourceAccountId, long targetAccountId,
                                BigDecimal amount, String description) {
        BigDecimal value = validateAmount(amount);
        if (sourceAccountId == targetAccountId) {
            throw new InvalidTransactionException(
                    "Source and target accounts must be different");
        }

        return tx.inTransaction(conn -> {
            // Always lock the lower id first. If two transfers run in
            // opposite directions at once (A->B and B->A), both wait for
            // the same row first instead of deadlocking.
            long firstId = Math.min(sourceAccountId, targetAccountId);
            long secondId = Math.max(sourceAccountId, targetAccountId);
            Account first = lockActiveAccount(conn, firstId);
            Account second = lockActiveAccount(conn, secondId);

            Account source = first.getAccountId() == sourceAccountId ? first : second;
            Account target = source == first ? second : first;

            debit(conn, source, value);

            BigDecimal targetBalance = target.getBalance().add(value);
            if (targetBalance.compareTo(MAX_AMOUNT) > 0) {
                throw new InvalidTransactionException(
                        "Transfer would exceed the target's maximum balance");
            }
            accountDao.updateBalance(conn, targetAccountId, targetBalance);

            return transactionDao.insert(conn, new Transaction(
                    sourceAccountId, targetAccountId, value,
                    TransactionType.TRANSFER, description));
        });
    }

    /** All transactions of an account, newest first. */
    public List<Transaction> getHistory(long accountId) {
        return tx.readOnly(conn -> {
            if (accountDao.findById(conn, accountId).isEmpty()) {
                throw new AccountNotFoundException(accountId);
            }
            return transactionDao.findByAccountId(conn, accountId);
        });
    }

    private Account lockActiveAccount(Connection conn, long accountId)
            throws SQLException {
        Account account = accountDao.findByIdForUpdate(conn, accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new AccountNotActiveException(accountId, account.getStatus());
        }
        return account;
    }

    private void debit(Connection conn, Account account, BigDecimal value)
            throws SQLException {
        if (account.getBalance().compareTo(value) < 0) {
            throw new InsufficientFundsException(
                    account.getAccountId(), account.getBalance(), value);
        }
        accountDao.updateBalance(conn, account.getAccountId(),
                account.getBalance().subtract(value));
    }

    /**
     * Checks that the amount is positive, has at most 2 decimal places
     * and fits the database column. Runs before any connection is opened.
     */
    static BigDecimal validateAmount(BigDecimal amount) {
        if (amount == null) {
            throw new InvalidTransactionException("Amount is required");
        }
        if (amount.signum() <= 0) {
            throw new InvalidTransactionException("Amount must be positive");
        }
        BigDecimal normalized = amount.stripTrailingZeros();
        if (normalized.scale() > 2) {
            throw new InvalidTransactionException(
                    "Amount can have at most 2 decimal places");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new InvalidTransactionException("Amount is too large");
        }
        return amount.setScale(2);
    }
}
