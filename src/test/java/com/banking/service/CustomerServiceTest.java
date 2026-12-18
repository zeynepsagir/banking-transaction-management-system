package com.banking.service;

import com.banking.exception.CustomerNotFoundException;
import com.banking.exception.DuplicateEmailException;
import com.banking.exception.InvalidTransactionException;
import com.banking.model.Customer;
import com.banking.support.DatabaseTest;
import com.banking.support.TestDatabase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CustomerServiceTest extends DatabaseTest {

    private CustomerService service;

    @BeforeEach
    void setUp() {
        service = new CustomerService(TestDatabase.provider());
    }

    @Test
    void registerTrimsNameAndLowercasesEmail() {
        Customer c = service.register("  Ayse Yilmaz ", " Ayse@Example.COM ");

        assertNotNull(c.getCustomerId());
        Customer stored = service.getById(c.getCustomerId());
        assertEquals("Ayse Yilmaz", stored.getFullName());
        assertEquals("ayse@example.com", stored.getEmail());
        assertNotNull(stored.getCreatedAt());
    }

    @Test
    void registerRejectsDuplicateEmailIgnoringCase() {
        service.register("Ayse", "ayse@example.com");
        assertThrows(DuplicateEmailException.class,
                () -> service.register("Someone Else", "AYSE@example.com"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "no-at-sign", "a@b", "a b@c.com", "@example.com"})
    void registerRejectsInvalidEmail(String email) {
        assertThrows(InvalidTransactionException.class,
                () -> service.register("Ayse", email));
    }

    @Test
    void registerRejectsBlankOrTooLongName() {
        assertThrows(InvalidTransactionException.class,
                () -> service.register("   ", "a@example.com"));
        assertThrows(InvalidTransactionException.class,
                () -> service.register("x".repeat(101), "a@example.com"));
    }

    @Test
    void listAllReturnsCustomersInIdOrder() {
        service.register("First", "first@example.com");
        service.register("Second", "second@example.com");

        List<Customer> all = service.listAll();
        assertEquals(2, all.size());
        assertEquals("First", all.get(0).getFullName());
        assertEquals("Second", all.get(1).getFullName());
    }

    @Test
    void getByIdThrowsForUnknownCustomer() {
        assertThrows(CustomerNotFoundException.class, () -> service.getById(999));
    }
}
