package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

public record StorePurchaseVerification(
        boolean accepted,
        String storeTransactionId,
        String purchaseToken,
        UUID obfuscatedUserId,
        String storeProductId,
        String environment,
        String failureCode,
        JsonNode rawPayload) {

    public static StorePurchaseVerification rejected(String code) {
        return new StorePurchaseVerification(false, null, null, null, null, null, code, null);
    }
}