package com.audition.platform.application.payment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CustomerPaymentLinkTokensTest {

    private final CustomerPaymentLinkTokens tokens = new CustomerPaymentLinkTokens();

    @Test
    void urlTokenIsAtLeast32BytesEncodedAndHashStable() {
        String raw = tokens.newUrlToken();
        assertTrue(raw.length() >= 43);
        String hash1 = tokens.hash(raw);
        String hash2 = tokens.hash(raw);
        assertEquals(hash1, hash2);
        assertEquals(64, hash1.length());
        assertNotEquals(raw, tokens.maskForLog(raw));
    }

    @Test
    void securityCodeAlphabetOnly() {
        String code = tokens.newSecurityCode();
        assertEquals(8, code.length());
        assertTrue(code.matches("[A-Z2-9]+"));
    }
}