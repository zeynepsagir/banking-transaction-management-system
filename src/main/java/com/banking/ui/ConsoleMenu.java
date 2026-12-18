package com.banking.ui;

import com.banking.enums.AccountType;
import com.banking.exception.BankingException;
import com.banking.exception.DataAccessException;
import com.banking.model.Account;
import com.banking.model.Customer;
import com.banking.model.Transaction;
import com.banking.service.AccountService;
import com.banking.service.CustomerService;
import com.banking.service.TransactionService;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Text menu for the banking system. Only talks to the service layer;
 * accounts are identified by account number, customers by id.
 */
public class ConsoleMenu {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final CustomerService customerService;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final ConsoleInput in;
    private final PrintStream out;

    public ConsoleMenu(CustomerService customerService,
                       AccountService accountService,
                       TransactionService transactionService,
                       ConsoleInput in, PrintStream out) {
        this.customerService = customerService;
        this.accountService = accountService;
        this.transactionService = transactionService;
        this.in = in;
        this.out = out;
    }

    public void run() {
        out.println("=== Banking Transaction Management System ===");
        try {
            while (true) {
                printMenu();
                String choice = in.readLine("Select: ");
                if (choice.equals("0")) {
                    break;
                }
                handle(choice);
            }
        } catch (ConsoleInput.EndOfInputException e) {
            out.println();
        }
        out.println("Goodbye.");
    }

    private void printMenu() {
        out.println();
        out.println(" 1) Register customer       2) List customers");
        out.println(" 3) Open account            4) List customer's accounts");
        out.println(" 5) Deposit                 6) Withdraw");
        out.println(" 7) Transfer                8) Account history");
        out.println(" 9) Block / unblock / close account");
        out.println(" 0) Exit");
    }

    private void handle(String choice) {
        try {
            switch (choice) {
                case "1" -> registerCustomer();
                case "2" -> listCustomers();
                case "3" -> openAccount();
                case "4" -> listAccounts();
                case "5" -> deposit();
                case "6" -> withdraw();
                case "7" -> transfer();
                case "8" -> showHistory();
                case "9" -> changeAccountStatus();
                default -> out.println("Unknown option: " + choice);
            }
        } catch (DataAccessException e) {
            out.println("Database error: " + e.getMessage());
        } catch (BankingException e) {
            out.println("Error: " + e.getMessage());
        }
    }

    private void registerCustomer() {
        String name = in.readNonEmpty("Full name: ");
        String email = in.readNonEmpty("Email: ");
        Customer customer = customerService.register(name, email);
        out.println("Customer registered with id " + customer.getCustomerId() + ".");
    }

    private void listCustomers() {
        List<Customer> customers = customerService.listAll();
        if (customers.isEmpty()) {
            out.println("No customers yet.");
            return;
        }
        out.printf("%-6s %-30s %s%n", "ID", "Name", "Email");
        for (Customer c : customers) {
            out.printf("%-6d %-30s %s%n",
                    c.getCustomerId(), c.getFullName(), c.getEmail());
        }
    }

    private void openAccount() {
        long customerId = in.readLong("Customer id: ");
        AccountType type = in.choose("Account type:", AccountType.values());
        Account account = accountService.openAccount(customerId, type);
        out.println("Account opened: " + account.getAccountNumber()
                + " (" + account.getAccountType() + ")");
    }

    private void listAccounts() {
        long customerId = in.readLong("Customer id: ");
        List<Account> accounts = accountService.listForCustomer(customerId);
        if (accounts.isEmpty()) {
            out.println("This customer has no accounts.");
            return;
        }
        out.printf("%-18s %-10s %15s  %s%n", "Number", "Type", "Balance", "Status");
        for (Account a : accounts) {
            out.printf("%-18s %-10s %15s  %s%n", a.getAccountNumber(),
                    a.getAccountType(), a.getBalance(), a.getStatus());
        }
    }

    private void deposit() {
        Account account = readAccount("Account number: ");
        BigDecimal amount = in.readAmount("Amount: ");
        String description = in.readLine("Description (optional): ");
        transactionService.deposit(account.getAccountId(), amount, emptyToNull(description));
        printNewBalance(account);
    }

    private void withdraw() {
        Account account = readAccount("Account number: ");
        BigDecimal amount = in.readAmount("Amount: ");
        String description = in.readLine("Description (optional): ");
        transactionService.withdraw(account.getAccountId(), amount, emptyToNull(description));
        printNewBalance(account);
    }

    private void transfer() {
        Account source = readAccount("From account number: ");
        Account target = readAccount("To account number: ");
        BigDecimal amount = in.readAmount("Amount: ");
        String description = in.readLine("Description (optional): ");

        if (!in.confirm("Transfer " + amount + " from " + source.getAccountNumber()
                + " to " + target.getAccountNumber() + "?")) {
            out.println("Transfer cancelled.");
            return;
        }
        transactionService.transfer(source.getAccountId(), target.getAccountId(),
                amount, emptyToNull(description));
        printNewBalance(source);
    }

    private void showHistory() {
        Account account = readAccount("Account number: ");
        List<Transaction> history = transactionService.getHistory(account.getAccountId());
        out.println("Account " + account.getAccountNumber()
                + "  balance: " + accountService.getById(account.getAccountId()).getBalance());
        if (history.isEmpty()) {
            out.println("No transactions yet.");
            return;
        }

        Map<Long, String> numbers = new HashMap<>();
        numbers.put(account.getAccountId(), account.getAccountNumber());

        out.printf("%-16s %-12s %16s  %-22s %s%n",
                "Date", "Type", "Amount", "Counterparty", "Description");
        for (Transaction t : history) {
            boolean outgoing = account.getAccountId().equals(t.getSourceAccountId());
            Long otherId = outgoing ? t.getTargetAccountId() : t.getSourceAccountId();
            String counterparty = otherId == null ? "-"
                    : (outgoing ? "to " : "from ")
                      + numbers.computeIfAbsent(otherId,
                            id -> accountService.getById(id).getAccountNumber());

            out.printf("%-16s %-12s %16s  %-22s %s%n",
                    t.getCreatedAt() == null ? "" : t.getCreatedAt().format(DATE_FORMAT),
                    t.getType(),
                    (outgoing ? "-" : "+") + t.getAmount(),
                    counterparty,
                    t.getDescription() == null ? "" : t.getDescription());
        }
    }

    private enum StatusAction { BLOCK, UNBLOCK, CLOSE }

    private void changeAccountStatus() {
        Account account = readAccount("Account number: ");
        out.println("Current status: " + account.getStatus());
        StatusAction action = in.choose("Action:", StatusAction.values());

        if (action == StatusAction.CLOSE
                && !in.confirm("Closing cannot be undone. Close "
                        + account.getAccountNumber() + "?")) {
            out.println("Cancelled.");
            return;
        }
        Account updated = switch (action) {
            case BLOCK -> accountService.block(account.getAccountId());
            case UNBLOCK -> accountService.unblock(account.getAccountId());
            case CLOSE -> accountService.close(account.getAccountId());
        };
        out.println("Account " + updated.getAccountNumber() + " is now " + updated.getStatus() + ".");
    }

    private Account readAccount(String prompt) {
        return accountService.getByNumber(in.readNonEmpty(prompt));
    }

    private void printNewBalance(Account account) {
        Account fresh = accountService.getById(account.getAccountId());
        out.println("Done. New balance of " + fresh.getAccountNumber()
                + ": " + fresh.getBalance());
    }

    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
