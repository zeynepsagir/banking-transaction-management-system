package com.banking.exception;

/**
 * Base class for all business errors in the banking system.
 * Unchecked, so service methods stay readable.
 */
public class BankingException extends RuntimeException {

    public BankingException(String message) {
        super(message);
    }

    public BankingException(String message, Throwable cause) {
        super(message, cause);
    }
}
