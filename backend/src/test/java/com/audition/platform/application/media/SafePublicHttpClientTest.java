package com.audition.platform.application.media;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.URI;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafePublicHttpClientTest {

    @Test
    void rejectsLoopbackPrivateAndLinkLocalAddresses() throws Exception {
        assertFalse(SafePublicHttpClient.publicAddress(InetAddress.getByName("127.0.0.1")));
        assertFalse(SafePublicHttpClient.publicAddress(InetAddress.getByName("10.0.0.8")));
        assertFalse(SafePublicHttpClient.publicAddress(InetAddress.getByName("192.168.1.10")));
        assertFalse(SafePublicHttpClient.publicAddress(InetAddress.getByName("169.254.1.1")));
        assertFalse(SafePublicHttpClient.publicAddress(InetAddress.getByName("::1")));
    }

    @Test
    void rejectsHttpAndDisallowedRedirectHosts() {
        Set<String> hosts = Set.of("www.youtube.com");
        assertThrows(Exception.class, () -> SafePublicHttpClient.assertAllowed(URI.create("http://www.youtube.com/oembed"), hosts));
        assertThrows(Exception.class, () -> SafePublicHttpClient.assertAllowed(URI.create("https://evil.example/oembed"), hosts));
        assertTrue(SafePublicHttpClient.hostAllowed("www.youtube.com", hosts));
        assertTrue(SafePublicHttpClient.hostAllowed("cdn.r2.dev", Set.of("*.r2.dev")));
    }

    @Test
    void readsAtMostMaxBytesPlusOneAndRejectsOversizedBodies() throws Exception {
        byte[] exact = SafePublicHttpClient.readLimited(new java.io.ByteArrayInputStream(new byte[8]), 8);
        assertTrue(exact.length == 8);

        CountingStream oversized = new CountingStream(64);
        assertThrows(java.io.IOException.class, () -> SafePublicHttpClient.readLimited(oversized, 8));
        assertTrue(oversized.bytesRead <= 9, "초과 응답의 나머지를 읽으면 안 된다");
    }

    private static final class CountingStream extends java.io.InputStream {
        private final int size;
        private int bytesRead;

        private CountingStream(int size) {
            this.size = size;
        }

        @Override
        public int read() {
            if (bytesRead >= size) return -1;
            bytesRead++;
            return 1;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            if (bytesRead >= size) return -1;
            int n = Math.min(length, size - bytesRead);
            bytesRead += n;
            return n;
        }
    }
}
