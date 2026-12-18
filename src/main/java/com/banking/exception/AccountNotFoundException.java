package com.banking.exception;

public class AccountNotFoundException extends BankingException {

    public AccountNotFoundException(long accountId) {
        super("Account not found: id=" + accountId);
    }

    public AccountNotFoundException(String accountNumber) {
        super("Account not found: number=" + accountNumber);
    }
}
