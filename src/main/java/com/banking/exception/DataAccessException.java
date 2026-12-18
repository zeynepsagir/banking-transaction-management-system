package com.banking.exception;

/** Wraps a SQLException so callers deal with one unchecked error type. */
public class DataAccessException extends BankingException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
