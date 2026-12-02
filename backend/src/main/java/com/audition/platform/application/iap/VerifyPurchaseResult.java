package com.audition.platform.application.iap;

import java.util.Map;
import java.util.UUID;

public record VerifyPurchaseResult(Map<String, Object> response, UUID googleReceiptIdForServerConsume) {

    public static VerifyPurchaseResult of(Map<String, Object> response, UUID googleReceiptIdForServerConsume) {
        return new VerifyPurchaseResult(response, googleReceiptIdForServerConsume);
    }
}