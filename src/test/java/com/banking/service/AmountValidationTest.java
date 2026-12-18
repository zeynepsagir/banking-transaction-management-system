package com.banking.service;

import com.banking.exception.InvalidTransactionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Unit tests for amount rules; no database needed. */
class AmountValidationTest {

    @ParameterizedTest
    @CsvSource({
            "100,              100.00",
            "10.5,             10.50",
            "10.50,            10.50",
            "10.500,           10.50",
            "0.01,             0.01",
            "9999999999999.99, 9999999999999.99"
    })
    void acceptsValidAmountsAndNormalizesToTwoDecimals(String input, String expected) {
        assertEquals(new BigDecimal(expected),
                TransactionService.validateAmount(new BigDecimal(input)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-0.01", "10.005", "0.001",
            "10000000000000", "99999999999999.99"})
    void rejectsInvalidAmounts(String input) {
        assertThrows(InvalidTransactionException.class,
                () -> TransactionService.validateAmount(new BigDecimal(input)));
    }

    @Test
    void rejectsNullAmount() {
        assertThrows(InvalidTransactionException.class,
                () -> TransactionService.validateAmount(null));
    }
}
