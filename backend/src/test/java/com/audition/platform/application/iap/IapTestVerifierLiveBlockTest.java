package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IapTestVerifierLiveBlockTest {

    @Test
    void testTokenRejectedForLiveEnvironment() {
        IapGuardProperties properties = new IapGuardProperties();
        properties.setTestVerifierEnabled(true);
        properties.setTestSigningSecret("secret");
        properties.setLiveEnabled(true);
        MockEnvironment env = new MockEnvironment()
                .withProperty("app.payment.mock.allowed", "true")
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "development");
        PaymentEnvironmentGuard paymentGuard = new PaymentEnvironmentGuard(env);
        IapEnvironmentGuard iapGuard = new IapEnvironmentGuard(paymentGuard, true, false);
        IapTestPurchaseVerifier verifier =
                new IapTestPurchaseVerifier(properties, iapGuard, paymentGuard, new ObjectMapper());
        assertTrue(verifier.permitsTestVerifier());
        UUID user = UUID.randomUUID();
        String orderNo = "ORD-LIVE-BLOCK";
        String productId = "sku";
        String token = verifier.mintToken(IapChannel.GOOGLE_PLAY, orderNo, productId, user);
        assertFalse(verifier.permitsToken("LIVE", token));
        var command = new StorePurchaseVerifier.VerifyStorePurchaseCommand(
                user, orderNo, productId, token, null, "LIVE");
        var result = verifier.tryVerify(IapChannel.GOOGLE_PLAY, command);
        assertEquals("TEST_VERIFIER_DISABLED", result.failureCode());
    }
}