package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GooglePlayPurchaseTypeTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void missingPurchaseTypeIsLive() {
        ObjectNode json = mapper.createObjectNode();
        json.put("purchaseState", 0);
        assertEquals("LIVE", GooglePlayPurchaseVerifier.ledgerEnvironmentFromPlay(json));
    }

    @Test
    void licenseTesterPurchaseTypeIsTest() {
        ObjectNode json = mapper.createObjectNode();
        json.put("purchaseType", 0);
        assertEquals("TEST", GooglePlayPurchaseVerifier.ledgerEnvironmentFromPlay(json));
    }

    @Test
    void promoAndRewardedTypesAreRejected() {
        ObjectNode promo = mapper.createObjectNode();
        promo.put("purchaseType", 1);
        ObjectNode rewarded = mapper.createObjectNode();
        rewarded.put("purchaseType", 2);
        assertNull(GooglePlayPurchaseVerifier.ledgerEnvironmentFromPlay(promo));
        assertNull(GooglePlayPurchaseVerifier.ledgerEnvironmentFromPlay(rewarded));
    }
}
