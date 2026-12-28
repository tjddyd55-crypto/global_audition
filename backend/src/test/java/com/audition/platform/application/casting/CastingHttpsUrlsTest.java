package com.audition.platform.application.casting;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CastingHttpsUrlsTest {

    @Test
    void acceptsHttpsAndRejectsUnsafeSchemes() {
        assertEquals("https://example.com/deck.pdf", CastingHttpsUrls.httpsOrNull(" https://example.com/deck.pdf "));
        assertEquals("https://meet.example.com/room", CastingHttpsUrls.httpsOrNull("HTTPS://meet.example.com/room"));
        assertNull(CastingHttpsUrls.httpsOrNull("javascript:alert(1)"));
        assertNull(CastingHttpsUrls.httpsOrNull("data:text/html,hi"));
        assertNull(CastingHttpsUrls.httpsOrNull("vbscript:msg"));
        assertNull(CastingHttpsUrls.httpsOrNull("file:///tmp/a"));
        assertNull(CastingHttpsUrls.httpsOrNull("http://example.com/a"));
        assertNull(CastingHttpsUrls.httpsOrNull("https://user:pass@example.com/a"));
        assertNull(CastingHttpsUrls.httpsOrNull("https://example.com/a b"));
        assertNull(CastingHttpsUrls.httpsOrNull("   "));
        assertNull(CastingHttpsUrls.httpsOrNull(null));
    }
}
