package com.banking.exception;

public class DuplicateEmailException extends BankingException {

    public DuplicateEmailException(String email) {
        super("A customer with this email already exists: " + email);
    }
}
