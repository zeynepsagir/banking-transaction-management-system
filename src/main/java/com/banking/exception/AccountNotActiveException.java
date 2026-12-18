package com.banking.exception;

import com.banking.enums.AccountStatus;

/** Thrown when money is moved in or out of a BLOCKED or CLOSED account. */
public class AccountNotActiveException extends BankingException {

    public AccountNotActiveException(long accountId, AccountStatus status) {
        super("Account " + accountId + " is " + status
                + "; only ACTIVE accounts can be used");
    }
}
