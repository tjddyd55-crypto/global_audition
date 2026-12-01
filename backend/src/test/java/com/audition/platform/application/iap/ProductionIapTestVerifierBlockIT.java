package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Production must never accept TEST-IAP tokens even if misconfigured properties enable the verifier.
 */
class ProductionIapTestVerifierBlockIT {

    @Test
    void productionBlocksTestVerifierEvenIfConfigured() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("app.payment.mock.allowed", "true")
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "production")
                .withProperty("app.iap.test.enabled", "true")
                .withProperty("app.iap.live.enabled", "true");
        PaymentEnvironmentGuard paymentGuard = new PaymentEnvironmentGuard(env);
        assertTrue(paymentGuard.production());

        IapGuardProperties properties = new IapGuardProperties();
        properties.setTestVerifierEnabled(true);
        properties.setTestSigningSecret("must-not-work");
        properties.setLiveEnabled(true);

        IapEnvironmentGuard iapGuard = new IapEnvironmentGuard(paymentGuard, true, true);
        IapTestPurchaseVerifier testVerifier =
                new IapTestPurchaseVerifier(properties, iapGuard, paymentGuard, new ObjectMapper());

        assertFalse(testVerifier.permitsTestVerifier());
        assertFalse(testVerifier.active());
        String token = IapTestPurchaseVerifier.TOKEN_PREFIX + "x.y";
        assertFalse(testVerifier.permitsToken("TEST", token));
        var command = new StorePurchaseVerifier.VerifyStorePurchaseCommand(
                UUID.randomUUID(), "ORD", "sku", token, null, "LIVE");
        var rejected = testVerifier.tryVerify(IapChannel.GOOGLE_PLAY, command);
        assertFalse(rejected.accepted());
    }
}