package com.banking.service;

import com.banking.enums.AccountType;
import com.banking.enums.TransactionType;
import com.banking.exception.AccountNotActiveException;
import com.banking.exception.AccountNotFoundException;
import com.banking.exception.InsufficientFundsException;
import com.banking.exception.InvalidTransactionException;
import com.banking.model.Transaction;
import com.banking.support.DatabaseTest;
import com.banking.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionServiceTest extends DatabaseTest {

    private TransactionService transactions;
    private AccountService accounts;
    private long a;
    private long b;

    @BeforeEach
    void setUp() {
        transactions = new TransactionService(TestDatabase.provider());
        accounts = new AccountService(TestDatabase.provider());
        long customer = new CustomerService(TestDatabase.provider())
                .register("Ayse", "ayse@example.com").getCustomerId();
        a = accounts.openAccount(customer, AccountType.CHECKING).getAccountId();
        b = accounts.openAccount(customer, AccountType.SAVINGS).getAccountId();
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static void assertBalance(String expected, long accountId) throws SQLException {
        assertEquals(money(expected), TestDatabase.balanceOf(accountId));
    }

    private static long transactionCount() throws SQLException {
        return TestDatabase.count("SELECT COUNT(*) FROM transactions");
    }

    // --- deposit ---------------------------------------------------------

    @Test
    void depositIncreasesBalanceAndRecordsTransaction() throws SQLException {
        Transaction t = transactions.deposit(a, money("100.5"), "Salary");

        assertBalance("100.50", a);
        assertNotNull(t.getTransactionId());
        assertNull(t.getSourceAccountId());
        assertEquals(a, t.getTargetAccountId());
        assertEquals(TransactionType.DEPOSIT, t.getType());
        assertEquals(money("100.50"), t.getAmount());
        assertEquals(1, transactionCount());
    }

    @Test
    void depositRejectsInvalidAmountWithoutTouchingDatabase() throws SQLException {
        assertThrows(InvalidTransactionException.class,
                () -> transactions.deposit(a, money("-5"), null));
        assertThrows(InvalidTransactionException.class,
                () -> transactions.deposit(a, money("1.001"), null));
        assertBalance("0.00", a);
        assertEquals(0, transactionCount());
    }

    @Test
    void depositIntoUnknownOrInactiveAccountFails() throws SQLException {
        assertThrows(AccountNotFoundException.class,
                () -> transactions.deposit(999, money("10"), null));

        accounts.block(a);
        assertThrows(AccountNotActiveException.class,
                () -> transactions.deposit(a, money("10"), null));
        assertBalance("0.00", a);
        assertEquals(0, transactionCount());
    }

    @Test
    void depositCannotExceedMaximumBalance() throws SQLException {
        TestDatabase.execute("UPDATE accounts SET balance = 9999999999999.00 WHERE account_id = ?", a);
        assertThrows(InvalidTransactionException.class,
                () -> transactions.deposit(a, money("1.00"), null));
        assertBalance("9999999999999.00", a);
    }

    // --- withdraw --------------------------------------------------------

    @Test
    void withdrawDecreasesBalanceAndRecordsTransaction() throws SQLException {
        transactions.deposit(a, money("100"), null);
        Transaction t = transactions.withdraw(a, money("30.25"), "ATM");

        assertBalance("69.75", a);
        assertEquals(a, t.getSourceAccountId());
        assertNull(t.getTargetAccountId());
        assertEquals(TransactionType.WITHDRAWAL, t.getType());
        assertEquals(2, transactionCount());
    }

    @Test
    void withdrawWholeBalanceLeavesZero() throws SQLException {
        transactions.deposit(a, money("50"), null);
        transactions.withdraw(a, money("50"), null);
        assertBalance("0.00", a);
    }

    @Test
    void withdrawMoreThanBalanceFailsAndChangesNothing() throws SQLException {
        transactions.deposit(a, money("50"), null);

        assertThrows(InsufficientFundsException.class,
                () -> transactions.withdraw(a, money("50.01"), null));
        assertBalance("50.00", a);
        assertEquals(1, transactionCount());
    }

    // --- transfer --------------------------------------------------------

    @Test
    void transferMovesMoneyAndRecordsOneTransaction() throws SQLException {
        transactions.deposit(a, money("200"), null);
        Transaction t = transactions.transfer(a, b, money("75.50"), "Rent");

        assertBalance("124.50", a);
        assertBalance("75.50", b);
        assertEquals(a, t.getSourceAccountId());
        assertEquals(b, t.getTargetAccountId());
        assertEquals(TransactionType.TRANSFER, t.getType());
        assertEquals(1, TestDatabase.count(
                "SELECT COUNT(*) FROM transactions WHERE type = 'TRANSFER'"));
    }

    @Test
    void transferWorksInBothIdOrders() throws SQLException {
        transactions.deposit(b, money("100"), null);
        transactions.transfer(b, a, money("40"), null); // higher id -> lower id
        assertBalance("40.00", a);
        assertBalance("60.00", b);
    }

    @Test
    void transferToSameAccountFails() {
        assertThrows(InvalidTransactionException.class,
                () -> transactions.transfer(a, a, money("1"), null));
    }

    @Test
    void transferWithInsufficientFundsChangesNothing() throws SQLException {
        transactions.deposit(a, money("10"), null);

        assertThrows(InsufficientFundsException.class,
                () -> transactions.transfer(a, b, money("10.01"), null));
        assertBalance("10.00", a);
        assertBalance("0.00", b);
        assertEquals(1, transactionCount());
    }

    @Test
    void transferToBlockedOrClosedAccountFails() throws SQLException {
        transactions.deposit(a, money("100"), null);

        accounts.block(b);
        assertThrows(AccountNotActiveException.class,
                () -> transactions.transfer(a, b, money("10"), null));
        assertThrows(AccountNotActiveException.class,
                () -> transactions.transfer(b, a, money("10"), null));

        accounts.unblock(b);
        accounts.close(b);
        assertThrows(AccountNotActiveException.class,
                () -> transactions.transfer(a, b, money("10"), null));

        assertBalance("100.00", a);
    }

    @Test
    void transferRollsBackDebitWhenCreditFails() throws SQLException {
        // The source is debited before the target's limit is checked,
        // so this proves the whole transfer is rolled back.
        transactions.deposit(a, money("100"), null);
        TestDatabase.execute("UPDATE accounts SET balance = 9999999999999.99 WHERE account_id = ?", b);

        assertThrows(InvalidTransactionException.class,
                () -> transactions.transfer(a, b, money("50"), null));
        assertBalance("100.00", a);
        assertBalance("9999999999999.99", b);
        assertEquals(1, transactionCount());
    }

    @Test
    void transferToUnknownAccountFails() throws SQLException {
        transactions.deposit(a, money("100"), null);
        assertThrows(AccountNotFoundException.class,
                () -> transactions.transfer(a, 999, money("10"), null));
        assertBalance("100.00", a);
    }

    // --- history ---------------------------------------------------------

    @Test
    void historyContainsAllAccountTransactionsNewestFirst() {
        transactions.deposit(a, money("100"), "first");
        transactions.withdraw(a, money("10"), "second");
        transactions.transfer(a, b, money("20"), "third");
        transactions.deposit(b, money("5"), "only b");

        List<Transaction> history = transactions.getHistory(a);
        assertEquals(3, history.size());
        assertEquals("third", history.get(0).getDescription());
        assertEquals("second", history.get(1).getDescription());
        assertEquals("first", history.get(2).getDescription());

        assertEquals(2, transactions.getHistory(b).size());
        assertThrows(AccountNotFoundException.class, () -> transactions.getHistory(999));
    }

    // --- concurrency -----------------------------------------------------

    @Test
    void concurrentOppositeTransfersKeepTotalAndDoNotDeadlock() throws Exception {
        transactions.deposit(a, money("1000"), null);
        transactions.deposit(b, money("1000"), null);

        int transfers = 200;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Transaction>> tasks = new ArrayList<>();
            for (int i = 0; i < transfers; i++) {
                boolean aToB = i % 2 == 0;
                tasks.add(() -> transactions.transfer(
                        aToB ? a : b, aToB ? b : a, money("3.33"), null));
            }
            for (Future<Transaction> f : pool.invokeAll(tasks, 60, TimeUnit.SECONDS)) {
                assertNotNull(f.get()); // rethrows any failure, e.g. a deadlock
            }
        } finally {
            pool.shutdownNow();
        }

        // Equal numbers each way: both balances are back where they started.
        assertBalance("1000.00", a);
        assertBalance("1000.00", b);
        assertEquals(transfers, TestDatabase.count(
                "SELECT COUNT(*) FROM transactions WHERE type = 'TRANSFER'"));
    }

    @Test
    void concurrentWithdrawalsNeverOverdraw() throws Exception {
        transactions.deposit(a, money("100"), null);

        ExecutorService pool = Executors.newFixedThreadPool(8);
        int succeeded = 0;
        int rejected = 0;
        try {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                tasks.add(() -> {
                    try {
                        transactions.withdraw(a, money("10"), null);
                        return true;
                    } catch (InsufficientFundsException e) {
                        return false;
                    }
                });
            }
            for (Future<Boolean> f : pool.invokeAll(tasks, 60, TimeUnit.SECONDS)) {
                if (f.get()) {
                    succeeded++;
                } else {
                    rejected++;
                }
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(10, succeeded);
        assertEquals(20, rejected);
        assertBalance("0.00", a);
        assertTrue(TestDatabase.balanceOf(a).signum() >= 0);
    }
}
