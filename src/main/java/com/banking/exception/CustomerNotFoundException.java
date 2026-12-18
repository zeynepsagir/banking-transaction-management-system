package com.banking.exception;

public class CustomerNotFoundException extends BankingException {

    public CustomerNotFoundException(long customerId) {
        super("Customer not found: id=" + customerId);
    }
}
