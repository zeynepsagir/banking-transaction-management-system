package com.banking.exception;

/** Thrown when a request breaks a business rule (bad amount, same account, ...). */
public class InvalidTransactionException extends BankingException {

    public InvalidTransactionException(String message) {
        super(message);
    }
}
