package com.audition.platform.application.iap;

import org.junit.jupiter.api.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GooglePlayPurchaseVerifierUrlEncodingTest {

    @Test
    void encodesPackageProductAndTokenPathSegments() {
        String url = GooglePlayPurchaseVerifier.productPurchaseUrl(
                "com.example.app",
                "sku/with/slashes",
                "token+special&chars");
        assertTrue(url.contains("/applications/com.example.app/"));
        String tokenSegment = url.substring(url.lastIndexOf("/tokens/") + "/tokens/".length());
        assertEquals("token+special&chars", URLDecoder.decode(tokenSegment, StandardCharsets.UTF_8));
        int productsIdx = url.indexOf("/purchases/products/");
        String productSegment = url.substring(productsIdx + "/purchases/products/".length(), url.indexOf("/tokens/"));
        assertEquals("sku/with/slashes", URLDecoder.decode(productSegment, StandardCharsets.UTF_8));
    }
}