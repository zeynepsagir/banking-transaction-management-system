package com.banking.service;

import com.banking.config.ConnectionProvider;
import com.banking.dao.CustomerDao;
import com.banking.exception.CustomerNotFoundException;
import com.banking.exception.DuplicateEmailException;
import com.banking.exception.InvalidTransactionException;
import com.banking.model.Customer;

import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class CustomerService {

    /** Simple sanity check, not full RFC 5322 validation. */
    private static final Pattern EMAIL =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final TransactionTemplate tx;
    private final CustomerDao customerDao;

    public CustomerService(ConnectionProvider connectionProvider) {
        this(new TransactionTemplate(connectionProvider), new CustomerDao());
    }

    public CustomerService(TransactionTemplate tx, CustomerDao customerDao) {
        this.tx = tx;
        this.customerDao = customerDao;
    }

    public Customer register(String fullName, String email) {
        String name = fullName == null ? "" : fullName.trim();
        String mail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);

        if (name.isEmpty() || name.length() > 100) {
            throw new InvalidTransactionException(
                    "Full name is required (max 100 characters)");
        }
        if (mail.length() > 150 || !EMAIL.matcher(mail).matches()) {
            throw new InvalidTransactionException("Invalid email: " + email);
        }

        return tx.inTransaction(conn -> {
            if (customerDao.findByEmail(conn, mail).isPresent()) {
                throw new DuplicateEmailException(mail);
            }
            try {
                return customerDao.insert(conn, new Customer(name, mail));
            } catch (SQLIntegrityConstraintViolationException e) {
                // Another request registered the same email in between.
                throw new DuplicateEmailException(mail);
            }
        });
    }

    public Customer getById(long customerId) {
        return tx.readOnly(conn -> customerDao.findById(conn, customerId))
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

    public List<Customer> listAll() {
        return tx.readOnly(customerDao::findAll);
    }
}
