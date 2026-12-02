package com.audition.platform.application.storage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicR2DeliveryUrlsTest {

    @Test
    void prefersCdnWhenConfigured() {
        String url = PublicR2DeliveryUrls.publicUrlFor(
                "audition/uuid.jpg",
                "https://cdn.example/",
                "https://api.example"
        );
        assertEquals("https://cdn.example/audition/uuid.jpg", url);
    }

    @Test
    void fallsBackToProxyPath() {
        String url = PublicR2DeliveryUrls.publicUrlFor(
                "profile/uuid.jpg",
                "",
                "https://frontend-develop-3d3e.up.railway.app"
        );
        assertEquals(
                "https://frontend-develop-3d3e.up.railway.app/api/public/r2/profile/uuid.jpg",
                url
        );
    }

    @Test
    void canDeliverWithEitherSource() {
        assertTrue(PublicR2DeliveryUrls.canDeliver("https://cdn/", ""));
        assertTrue(PublicR2DeliveryUrls.canDeliver("", "http://localhost:8080"));
        assertFalse(PublicR2DeliveryUrls.canDeliver("", ""));
    }
}