package com.example._003.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountInputTest {
    @Test
    void rejectsMissingAndBlankPasswords() {
        assertFalse(AccountInput.validPassword(null));
        assertFalse(AccountInput.validPassword(""));
        assertFalse(AccountInput.validPassword("   "));
    }

    @Test
    void acceptsPasswordsAtTheBcryptLimit() {
        assertTrue(AccountInput.validPassword("a".repeat(72)));
        assertTrue(AccountInput.validPassword("密".repeat(24)));
    }

    @Test
    void rejectsPasswordsExceeding72Utf8Bytes() {
        assertFalse(AccountInput.validPassword("a".repeat(73)));
        assertFalse(AccountInput.validPassword("密".repeat(24) + "a"));
    }
}
