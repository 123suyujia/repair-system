package edu.repair.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordTest {
    @Test
    void hashThenVerify() {
        String stored = Password.hash("demo123");
        assertTrue(stored.startsWith("pbkdf2_sha256$"));
        assertTrue(Password.verify("demo123", stored));
        assertFalse(Password.verify("demo124", stored));
        assertFalse(Password.verify(null, stored));
        assertFalse(Password.verify("demo123", null));
    }

    @Test
    void samePasswordGetsDifferentSalt() {
        assertNotEquals(Password.hash("demo123"), Password.hash("demo123"));
    }
}
