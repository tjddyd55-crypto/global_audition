package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GooglePubSubPushAuthTest {

    @Test
    void testRtdnTokenAcceptedInDevelopment() {
        IapGuardProperties props = new IapGuardProperties();
        props.setTestVerifierEnabled(true);
        props.setTestSigningSecret("rtdn-secret");
        MockEnvironment env = new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "development");
        PaymentEnvironmentGuard payment = new PaymentEnvironmentGuard(env);
        GooglePubSubPushAuth auth = new GooglePubSubPushAuth(props, payment, "https://example/audience", "");
        String bearer = GooglePubSubPushAuth.mintTestRtdnAuth("https://example/audience", "rtdn-secret");
        assertTrue(auth.verifyAuthorization("Bearer " + bearer));
    }

    @Test
    void rejectsBearerWhenAudienceConfiguredAndTokenInvalid() {
        IapGuardProperties props = new IapGuardProperties();
        props.setTestVerifierEnabled(true);
        props.setTestSigningSecret("rtdn-secret");
        MockEnvironment env = new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "development");
        PaymentEnvironmentGuard payment = new PaymentEnvironmentGuard(env);
        GooglePubSubPushAuth auth = new GooglePubSubPushAuth(props, payment, "https://example/audience", "");
        assertFalse(auth.verifyAuthorization("Bearer invalid"));
        assertFalse(auth.verifyAuthorization(null));
    }

    @Test
    void productionRequiresNonTestTokenWhenAuthRequired() {
        IapGuardProperties props = new IapGuardProperties();
        props.setLiveEnabled(true);
        props.setTestVerifierEnabled(true);
        props.setTestSigningSecret("rtdn-secret");
        MockEnvironment env = new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production");
        PaymentEnvironmentGuard payment = new PaymentEnvironmentGuard(env);
        GooglePubSubPushAuth auth = new GooglePubSubPushAuth(props, payment, "https://example/audience", "");
        String testBearer = GooglePubSubPushAuth.mintTestRtdnAuth("https://example/audience", "rtdn-secret");
        assertFalse(auth.verifyAuthorization("Bearer " + testBearer));
    }
}