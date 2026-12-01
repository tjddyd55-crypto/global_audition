package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IapTestPurchaseVerifierTest {

    @Test
    void mintedTokenVerifiesForMatchingOrder() {
        IapGuardProperties properties = new IapGuardProperties();
        properties.setTestVerifierEnabled(true);
        properties.setTestSigningSecret("unit-test-secret");
        MockEnvironment env = new MockEnvironment()
                .withProperty("app.payment.mock.allowed", "true")
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "development");
        PaymentEnvironmentGuard paymentGuard = new PaymentEnvironmentGuard(env);
        IapEnvironmentGuard iapGuard = new IapEnvironmentGuard(paymentGuard, true, false);
        IapTestPurchaseVerifier verifier =
                new IapTestPurchaseVerifier(properties, iapGuard, paymentGuard, new ObjectMapper());
        UUID user = UUID.randomUUID();
        String orderNo = "ORD-TEST";
        String productId = "credits_3";
        String token = verifier.mintToken(IapChannel.GOOGLE_PLAY, orderNo, productId, user);
        var command = new StorePurchaseVerifier.VerifyStorePurchaseCommand(
                user, orderNo, productId, token, null, "TEST");
        StorePurchaseVerification result = verifier.tryVerify(IapChannel.GOOGLE_PLAY, command);
        assertTrue(result.accepted());
        assertFalse(verifier.tryVerify(IapChannel.APPLE_IAP, command).accepted());
    }
}