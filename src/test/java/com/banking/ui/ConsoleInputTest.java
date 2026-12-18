package com.banking.ui;

import com.banking.enums.AccountType;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleInputTest {

    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    private ConsoleInput inputOf(String text) {
        return new ConsoleInput(new BufferedReader(new StringReader(text)),
                new PrintStream(output, true, StandardCharsets.UTF_8));
    }

    private String printed() {
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void readAmountAcceptsDotAndComma() {
        ConsoleInput in = inputOf("150.75\n150,75\n");
        assertEquals(new BigDecimal("150.75"), in.readAmount("> "));
        assertEquals(new BigDecimal("150.75"), in.readAmount("> "));
    }

    @Test
    void readAmountAsksAgainOnInvalidInput() {
        ConsoleInput in = inputOf("abc\n\n42\n");
        assertEquals(new BigDecimal("42"), in.readAmount("> "));
        assertTrue(printed().contains("Please enter an amount"));
    }

    @Test
    void readLongRejectsNonPositiveAndText() {
        ConsoleInput in = inputOf("x\n0\n-3\n7\n");
        assertEquals(7L, in.readLong("> "));
    }

    @Test
    void readNonEmptyTrimsAndSkipsBlankLines() {
        ConsoleInput in = inputOf("   \n  Ayse  \n");
        assertEquals("Ayse", in.readNonEmpty("> "));
    }

    @Test
    void chooseReturnsSelectedOptionAfterRetries() {
        ConsoleInput in = inputOf("0\n3\nfoo\n2\n");
        assertEquals(AccountType.SAVINGS, in.choose("Type:", AccountType.values()));
    }

    @Test
    void confirmAcceptsOnlyYes() {
        ConsoleInput in = inputOf("y\nYES\nn\n\n");
        assertTrue(in.confirm("?"));
        assertTrue(in.confirm("?"));
        assertFalse(in.confirm("?"));
        assertFalse(in.confirm("?"));
    }

    @Test
    void endOfInputThrows() {
        ConsoleInput in = inputOf("");
        assertThrows(ConsoleInput.EndOfInputException.class, () -> in.readLine("> "));
    }
}
