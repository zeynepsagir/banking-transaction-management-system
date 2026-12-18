package com.banking.service;

import com.banking.enums.AccountStatus;
import com.banking.enums.AccountType;
import com.banking.exception.AccountNotFoundException;
import com.banking.exception.CustomerNotFoundException;
import com.banking.exception.InvalidTransactionException;
import com.banking.model.Account;
import com.banking.support.DatabaseTest;
import com.banking.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountServiceTest extends DatabaseTest {

    private AccountService accounts;
    private long customerId;

    @BeforeEach
    void setUp() {
        accounts = new AccountService(TestDatabase.provider());
        customerId = new CustomerService(TestDatabase.provider())
                .register("Ayse", "ayse@example.com").getCustomerId();
    }

    @Test
    void openAccountStartsActiveWithZeroBalanceAndSixteenDigitNumber() {
        Account a = accounts.openAccount(customerId, AccountType.CHECKING);

        Account stored = accounts.getById(a.getAccountId());
        assertEquals(AccountStatus.ACTIVE, stored.getStatus());
        assertEquals(AccountType.CHECKING, stored.getAccountType());
        assertEquals(0, stored.getBalance().compareTo(BigDecimal.ZERO));
        assertTrue(stored.getAccountNumber().matches("[1-9]\\d{15}"),
                "unexpected number: " + stored.getAccountNumber());
        assertEquals(a.getAccountId(),
                accounts.getByNumber(stored.getAccountNumber()).getAccountId());
    }

    @Test
    void openAccountGivesDifferentNumbers() {
        Account a = accounts.openAccount(customerId, AccountType.CHECKING);
        Account b = accounts.openAccount(customerId, AccountType.SAVINGS);
        assertNotEquals(a.getAccountNumber(), b.getAccountNumber());
        assertEquals(2, accounts.listForCustomer(customerId).size());
    }

    @Test
    void openAccountRejectsUnknownCustomerAndMissingType() {
        assertThrows(CustomerNotFoundException.class,
                () -> accounts.openAccount(999, AccountType.SAVINGS));
        assertThrows(InvalidTransactionException.class,
                () -> accounts.openAccount(customerId, null));
    }

    @Test
    void listForCustomerReturnsOnlyThatCustomersAccounts() {
        long other = new CustomerService(TestDatabase.provider())
                .register("Mehmet", "mehmet@example.com").getCustomerId();
        accounts.openAccount(customerId, AccountType.CHECKING);
        accounts.openAccount(other, AccountType.SAVINGS);

        List<Account> list = accounts.listForCustomer(customerId);
        assertEquals(1, list.size());
        assertEquals(customerId, list.get(0).getCustomerId());
        assertThrows(CustomerNotFoundException.class, () -> accounts.listForCustomer(999));
    }

    @Test
    void blockAndUnblock() {
        long id = accounts.openAccount(customerId, AccountType.CHECKING).getAccountId();

        assertEquals(AccountStatus.BLOCKED, accounts.block(id).getStatus());
        assertEquals(AccountStatus.BLOCKED, accounts.getById(id).getStatus());
        assertThrows(InvalidTransactionException.class, () -> accounts.block(id));

        assertEquals(AccountStatus.ACTIVE, accounts.unblock(id).getStatus());
        assertThrows(InvalidTransactionException.class, () -> accounts.unblock(id));
    }

    @Test
    void closeRequiresZeroBalance() throws SQLException {
        long id = accounts.openAccount(customerId, AccountType.CHECKING).getAccountId();
        TestDatabase.execute("UPDATE accounts SET balance = 10 WHERE account_id = ?", id);

        assertThrows(InvalidTransactionException.class, () -> accounts.close(id));
        assertEquals(AccountStatus.ACTIVE, accounts.getById(id).getStatus());
    }

    @Test
    void closedAccountCannotBeChanged() {
        long id = accounts.openAccount(customerId, AccountType.CHECKING).getAccountId();
        assertEquals(AccountStatus.CLOSED, accounts.close(id).getStatus());

        assertThrows(InvalidTransactionException.class, () -> accounts.unblock(id));
        assertThrows(InvalidTransactionException.class, () -> accounts.block(id));
        assertEquals(AccountStatus.CLOSED, accounts.getById(id).getStatus());
    }

    @Test
    void unknownAccountThrows() {
        assertThrows(AccountNotFoundException.class, () -> accounts.getById(999));
        assertThrows(AccountNotFoundException.class, () -> accounts.getByNumber("123"));
        assertThrows(AccountNotFoundException.class, () -> accounts.block(999));
    }
}
