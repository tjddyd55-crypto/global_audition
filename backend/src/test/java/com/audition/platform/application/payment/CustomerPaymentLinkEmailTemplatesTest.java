package com.audition.platform.application.payment;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CustomerPaymentLinkEmailTemplatesTest {

    @Test
    void allEightLocalesHaveSubjectAndBody() {
        Instant expires = Instant.parse("2026-12-31T00:00:00Z");
        for (String locale : CustomerPaymentLinkEmailTemplates.LOCALES) {
            Map<String, String> mail = CustomerPaymentLinkEmailTemplates.build(locale, "https://example.com/pay/c/x", expires);
            assertFalse(mail.get("subject").isBlank());
            assertTrue(mail.get("body").contains("https://example.com/pay/c/x"));
            assertTrue(mail.get("body").contains("2026-12-31"));
        }
    }

    @Test
    void englishBodyKeepsCanonicalWording() {
        Map<String, String> mail = CustomerPaymentLinkEmailTemplates.build(
                "en", "https://example.com/pay/c/t", Instant.parse("2026-12-02T00:00:00Z"));
        assertEquals("GLOBAL AUDITION — Secure Credit Payment", mail.get("subject"));
        assertTrue(mail.get("body").contains("Thank you for contacting GLOBAL AUDITION Support."));
        assertTrue(mail.get("body").contains("Payment Link:"));
    }
}