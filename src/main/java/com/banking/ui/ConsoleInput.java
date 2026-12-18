package com.banking.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

/**
 * Reads and parses user input from the console, asking again
 * until the value is valid. Throws {@link EndOfInputException}
 * when the input stream ends (e.g. Ctrl+D).
 */
public class ConsoleInput {

    public static class EndOfInputException extends RuntimeException {
    }

    private final BufferedReader reader;
    private final PrintStream out;

    public ConsoleInput() {
        this(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)),
                System.out);
    }

    public ConsoleInput(BufferedReader reader, PrintStream out) {
        this.reader = reader;
        this.out = out;
    }

    /** Reads a line; may be empty. */
    public String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            String line = reader.readLine();
            if (line == null) {
                throw new EndOfInputException();
            }
            return line.trim();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String readNonEmpty(String prompt) {
        while (true) {
            String line = readLine(prompt);
            if (!line.isEmpty()) {
                return line;
            }
            out.println("  Value cannot be empty.");
        }
    }

    public long readLong(String prompt) {
        while (true) {
            String line = readLine(prompt);
            try {
                long value = Long.parseLong(line);
                if (value > 0) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // fall through to the message below
            }
            out.println("  Please enter a positive whole number.");
        }
    }

    /**
     * Reads a money amount. Accepts "150", "150.75" and "150,75".
     * Range and decimal checks are left to the service layer.
     */
    public BigDecimal readAmount(String prompt) {
        while (true) {
            String line = readLine(prompt);
            if (line.indexOf(',') >= 0 && line.indexOf('.') < 0) {
                line = line.replace(',', '.');
            }
            try {
                return new BigDecimal(line);
            } catch (NumberFormatException e) {
                out.println("  Please enter an amount such as 150 or 150.75.");
            }
        }
    }

    /** Lets the user pick one of the given options by number (1-based). */
    public <E> E choose(String title, E[] options) {
        out.println(title);
        for (int i = 0; i < options.length; i++) {
            out.println("  " + (i + 1) + ") " + options[i]);
        }
        while (true) {
            String line = readLine("Choice: ");
            try {
                int index = Integer.parseInt(line);
                if (index >= 1 && index <= options.length) {
                    return options[index - 1];
                }
            } catch (NumberFormatException ignored) {
                // fall through to the message below
            }
            out.println("  Please enter a number between 1 and " + options.length + ".");
        }
    }

    public boolean confirm(String prompt) {
        String answer = readLine(prompt + " (y/n): ");
        return answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes");
    }
}
