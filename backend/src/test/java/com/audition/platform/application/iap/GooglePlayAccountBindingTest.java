package com.audition.platform.application.iap;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GooglePlayAccountBindingTest {

    @Test
    void rejectsMissingOrMismatchedObfuscatedAccount() {
        UUID expected = UUID.randomUUID();
        assertNull(GooglePlayPurchaseVerifier.parseObfuscatedUser(null, expected));
        assertNull(GooglePlayPurchaseVerifier.parseObfuscatedUser("", expected));
        assertNull(GooglePlayPurchaseVerifier.parseObfuscatedUser(UUID.randomUUID().toString(), expected));
        assertEquals(expected, GooglePlayPurchaseVerifier.parseObfuscatedUser(expected.toString(), expected));
    }
}