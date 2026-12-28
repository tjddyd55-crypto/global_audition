package com.audition.platform.application.notifications;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IosPushInstallationsTest {

    @Test
    void acceptsHexApnsTokenAndNormalizesCase() {
        String token = "A".repeat(64);
        assertEquals("a".repeat(64), IosPushInstallations.normalizeToken(token));
        assertEquals("ab".repeat(32), IosPushInstallations.normalizeToken("<" + "ab".repeat(32) + ">"));
    }

    @Test
    void rejectsExpoTokenAndShortValues() {
        assertThrows(ResponseStatusException.class,
                () -> IosPushInstallations.normalizeToken("ExponentPushToken[abcdefghijk]"));
        assertThrows(ResponseStatusException.class, () -> IosPushInstallations.normalizeToken("abcd"));
        assertThrows(ResponseStatusException.class, () -> IosPushInstallations.normalizeToken(null));
    }
}
