package com.teaworks.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    @Test
    void verifiesMatchingPassword() {
        String storedHash = PasswordHasher.hash("manager123");

        boolean matched = PasswordHasher.verify("manager123", storedHash);

        assertTrue(matched);
    }

    @Test
    void rejectsNonMatchingPassword() {
        String storedHash = PasswordHasher.hash("manager123");

        boolean matched = PasswordHasher.verify("wrongpass", storedHash);

        assertFalse(matched);
    }

    @Test
    void verifiesMatchingPin() {
        String storedHash = PasswordHasher.hash("1004");

        boolean matched = PasswordHasher.verify("1004", storedHash);

        assertTrue(matched);
    }

    @Test
    void producesUniqueSaltsForIdenticalPins() {
        String firstHash = PasswordHasher.hash("1004");
        String secondHash = PasswordHasher.hash("1004");

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void rejectsEmptySecret() {
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(""));
    }

    @Test
    void rejectsNullSecret() {
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.hash(null));
    }

    @Test
    void rejectsMalformedStoredHash() {
        boolean matched = PasswordHasher.verify("1004", "not-a-valid-hash");

        assertFalse(matched);
    }
}
