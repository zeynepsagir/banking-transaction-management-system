package com.banking.service;

import com.banking.config.ConnectionProvider;
import com.banking.dao.AccountDao;
import com.banking.dao.CustomerDao;
import com.banking.enums.AccountStatus;
import com.banking.enums.AccountType;
import com.banking.exception.AccountNotFoundException;
import com.banking.exception.BankingException;
import com.banking.exception.CustomerNotFoundException;
import com.banking.exception.InvalidTransactionException;
import com.banking.model.Account;

import java.security.SecureRandom;
import java.util.List;

public class AccountService {

    private static final int ACCOUNT_NUMBER_DIGITS = 16;
    private static final int MAX_NUMBER_ATTEMPTS = 5;

    private final TransactionTemplate tx;
    private final AccountDao accountDao;
    private final CustomerDao customerDao;
    private final SecureRandom random = new SecureRandom();

    public AccountService(ConnectionProvider connectionProvider) {
        this(new TransactionTemplate(connectionProvider),
                new AccountDao(), new CustomerDao());
    }

    public AccountService(TransactionTemplate tx, AccountDao accountDao,
                          CustomerDao customerDao) {
        this.tx = tx;
        this.accountDao = accountDao;
        this.customerDao = customerDao;
    }

    /** Opens a new ACTIVE account with zero balance and a unique number. */
    public Account openAccount(long customerId, AccountType type) {
        if (type == null) {
            throw new InvalidTransactionException("Account type is required");
        }
        return tx.inTransaction(conn -> {
            if (customerDao.findById(conn, customerId).isEmpty()) {
                throw new CustomerNotFoundException(customerId);
            }
            for (int i = 0; i < MAX_NUMBER_ATTEMPTS; i++) {
                String number = generateAccountNumber();
                if (accountDao.findByAccountNumber(conn, number).isEmpty()) {
                    return accountDao.insert(conn,
                            new Account(customerId, number, type));
                }
            }
            throw new BankingException("Could not generate a unique account number");
        });
    }

    public Account getById(long accountId) {
        return tx.readOnly(conn -> accountDao.findById(conn, accountId))
                .orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    public Account getByNumber(String accountNumber) {
        return tx.readOnly(conn -> accountDao.findByAccountNumber(conn, accountNumber))
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    public List<Account> listForCustomer(long customerId) {
        return tx.readOnly(conn -> {
            if (customerDao.findById(conn, customerId).isEmpty()) {
                throw new CustomerNotFoundException(customerId);
            }
            return accountDao.findByCustomerId(conn, customerId);
        });
    }

    public Account block(long accountId) {
        return changeStatus(accountId, AccountStatus.BLOCKED);
    }

    public Account unblock(long accountId) {
        return changeStatus(accountId, AccountStatus.ACTIVE);
    }

    /** Closes the account. Only allowed when its balance is zero. */
    public Account close(long accountId) {
        return changeStatus(accountId, AccountStatus.CLOSED);
    }

    private Account changeStatus(long accountId, AccountStatus newStatus) {
        return tx.inTransaction(conn -> {
            Account account = accountDao.findByIdForUpdate(conn, accountId)
                    .orElseThrow(() -> new AccountNotFoundException(accountId));
            checkStatusChange(account, newStatus);
            accountDao.updateStatus(conn, accountId, newStatus);
            account.setStatus(newStatus);
            return account;
        });
    }

    private static void checkStatusChange(Account account, AccountStatus newStatus) {
        AccountStatus current = account.getStatus();
        if (current == AccountStatus.CLOSED) {
            throw new InvalidTransactionException("A closed account cannot be changed");
        }
        if (current == newStatus) {
            throw new InvalidTransactionException("Account is already " + newStatus);
        }
        if (newStatus == AccountStatus.CLOSED
                && account.getBalance().signum() != 0) {
            throw new InvalidTransactionException(
                    "Account balance must be zero before closing (balance="
                    + account.getBalance() + ")");
        }
    }

    private String generateAccountNumber() {
        StringBuilder sb = new StringBuilder(ACCOUNT_NUMBER_DIGITS);
        sb.append(1 + random.nextInt(9)); // no leading zero
        for (int i = 1; i < ACCOUNT_NUMBER_DIGITS; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}
