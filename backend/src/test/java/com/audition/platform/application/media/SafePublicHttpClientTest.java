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
}
