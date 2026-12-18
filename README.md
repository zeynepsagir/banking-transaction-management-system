# Banking Transaction Management System

A Java console application for managing bank customers, accounts and money
transactions on MySQL. It focuses on correctness: every balance change runs in
a database transaction, account rows are locked during updates, and business
rules are checked both in Java and in the database schema.

## Features

- **Customers:** register with name and email (validated, normalized, unique)
- **Accounts:** open checking or savings accounts with a unique 16-digit
  number; block, unblock and close them (closing requires a zero balance)
- **Transactions:** deposit, withdraw and transfer, with a full history per
  account showing direction and counterparty
- **Safe money handling**
  - `BigDecimal` and `DECIMAL(15,2)` for all amounts; amounts must be
    positive with at most two decimal places
  - Each operation is atomic: the balance change and the transaction record
    are saved together or rolled back together
  - Rows are locked with `SELECT ... FOR UPDATE`, so concurrent operations
    cannot overdraw an account or lose an update
  - Transfers lock accounts in ascending id order to avoid deadlocks
  - Only `ACTIVE` accounts can send or receive money
- **Defense in depth:** the schema itself rejects negative balances,
  non-positive amounts and transactions with the wrong source/target for
  their type

## Tech stack

Java 21 · Maven · MySQL 8 · JDBC (MySQL Connector/J) · JUnit 5

## Architecture

```
Console (ui)  →  Services  →  DAOs  →  MySQL
```

| Package | Responsibility |
|---|---|
| `com.banking.ui` | Console menu and input parsing; talks only to services |
| `com.banking.service` | Business rules and transaction boundaries (`TransactionTemplate`) |
| `com.banking.dao` | SQL with `PreparedStatement`; every method receives the `Connection` to use, so several calls can share one transaction |
| `com.banking.model` | `Customer`, `Account`, `Transaction` |
| `com.banking.enums` | `AccountType`, `AccountStatus`, `TransactionType` |
| `com.banking.exception` | Business errors under `BankingException` |
| `com.banking.config` | Database settings and `ConnectionProvider` |

### Database

`database/schema.sql` creates three tables:

- `customers` — `email` is unique
- `accounts` — belongs to a customer; `balance >= 0`
- `transactions` — `DEPOSIT` has only a target, `WITHDRAWAL` only a source,
  `TRANSFER` both (and they must differ)

## Getting started

### Requirements

- JDK 21 or newer
- Maven 3.9+
- MySQL 8.0.16+ (needed for `CHECK` constraints)

### 1. Create the database

```bash
mysql -u root -p < database/schema.sql
```

### 2. Configure the connection

```bash
cp src/main/resources/db.properties.example src/main/resources/db.properties
```

Then edit `db.properties`:

```properties
db.url=jdbc:mysql://localhost:3306/banking_db
db.user=root
db.password=your_password
```

`db.properties` is git-ignored. You can use the environment variables
`DB_URL`, `DB_USER` and `DB_PASSWORD` instead; they take priority over the
file.

### 3. Run

```bash
mvn compile exec:java
```

```
=== Banking Transaction Management System ===

 1) Register customer       2) List customers
 3) Open account            4) List customer's accounts
 5) Deposit                 6) Withdraw
 7) Transfer                8) Account history
 9) Block / unblock / close account
 0) Exit
```

Example account history:

```
Account 3846608929862350  balance: 499.50
Date             Type                   Amount  Counterparty           Description
2026-12-18 21:29 TRANSFER              -300.00  to 2127987885219891    Rent
2026-12-18 21:29 WITHDRAWAL            -200.50  -
2026-12-18 21:29 DEPOSIT              +1000.00  -                      Salary
```

## Tests

```bash
mvn test
```

- **Unit tests** check amount validation and console input parsing; they
  need no database.
- **Integration tests** run the services against a real MySQL database
  named `banking_test_db`, which is recreated from `schema.sql` on every run
  (your `banking_db` is never touched). They cover rollback of a failed
  transfer, 200 concurrent opposite-direction transfers without deadlock, and
  30 concurrent withdrawals that never overdraw.

Integration tests connect to `jdbc:mysql://localhost:3306/` as `root` with no
password by default. Override with `TEST_DB_HOST_URL`, `TEST_DB_USER` and
`TEST_DB_PASSWORD`. If MySQL cannot be reached, they are skipped and the unit
tests still run.

## Project structure

```
├── database/schema.sql
├── src/main/java/com/banking/
│   ├── Main.java
│   ├── config/      DatabaseConfig, ConnectionProvider
│   ├── dao/         CustomerDao, AccountDao, TransactionDao
│   ├── enums/
│   ├── exception/
│   ├── model/
│   ├── service/     CustomerService, AccountService, TransactionService, TransactionTemplate
│   └── ui/          ConsoleMenu, ConsoleInput
├── src/main/resources/db.properties.example
└── src/test/java/com/banking/
    ├── service/     service integration tests, amount validation
    ├── support/     TestDatabase, DatabaseTest
    └── ui/          ConsoleInputTest
```

## License

[MIT](LICENSE)
