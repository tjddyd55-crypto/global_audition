package com.audition.platform.application.iap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GooglePlayPurchaseConsumerUrlTest {

    @Test
    void consumeUrlAppendsConsumeAction() {
        String url = GooglePlayPurchaseConsumer.productConsumeUrl(
                "com.globalaudition.app", "credits_3", "token-abc");
        assertTrue(url.endsWith(":consume"));
        assertTrue(url.contains("/purchases/products/credits_3/tokens/"));
    }
}