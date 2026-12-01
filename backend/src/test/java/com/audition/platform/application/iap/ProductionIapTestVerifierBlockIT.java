package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "RAILWAY_ENVIRONMENT_NAME=production",
        "app.payment.mock.allowed=true",
        "app.iap.test-verifier.enabled=true",
        "app.iap.test-signing-secret=must-not-work",
        "app.iap.live.enabled=true",
})
class ProductionIapTestVerifierBlockIT {

    @Autowired private IapTestPurchaseVerifier testVerifier;
    @Autowired private PaymentEnvironmentGuard paymentGuard;

    @Test
    void productionBlocksTestVerifierEvenIfConfigured() {
        assertTrue(paymentGuard.production());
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