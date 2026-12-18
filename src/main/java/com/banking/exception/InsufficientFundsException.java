package com.banking.exception;

import java.math.BigDecimal;

public class InsufficientFundsException extends BankingException {

    public InsufficientFundsException(long accountId, BigDecimal balance,
                                      BigDecimal requested) {
        super("Insufficient funds in account " + accountId
                + ": balance=" + balance + ", requested=" + requested);
    }
}
