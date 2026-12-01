package com.audition.platform.application.iap;

import java.util.UUID;

public interface StorePurchaseVerifier {

    IapChannel channel();

    StorePurchaseVerification verify(VerifyStorePurchaseCommand command);

    record VerifyStorePurchaseCommand(
            UUID userId,
            String orderNo,
            String storeProductId,
            String purchaseToken,
            String signedTransaction,
            String environment) {}
}