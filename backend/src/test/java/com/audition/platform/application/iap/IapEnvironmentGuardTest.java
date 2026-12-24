package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IapEnvironmentGuardTest {

    private static PaymentEnvironmentGuard production() {
        return new PaymentEnvironmentGuard(new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production"));
    }

    @Test
    void liveOffInProductionAcceptsOnlyAppleSandbox() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), true, false, true);
        assertFalse(guard.testCheckoutAllowed());
        assertFalse(guard.liveCheckoutAllowed());
        assertEquals("TEST", guard.resolveOrderEnvironment(IapChannel.APPLE_IAP));
        assertNull(guard.resolveOrderEnvironment(IapChannel.GOOGLE_PLAY));
        assertTrue(guard.storeEnvironmentAccepted(IapChannel.APPLE_IAP, "TEST"));
        assertFalse(guard.storeEnvironmentAccepted(IapChannel.APPLE_IAP, "LIVE"));
        assertFalse(guard.storeEnvironmentAccepted(IapChannel.GOOGLE_PLAY, "TEST"));
        assertFalse(guard.googleTestCheckoutAllowed());
        assertFalse(guard.storeEnvironmentAccepted(IapChannel.APPLE_IAP, null));
    }

    @Test
    void googleLicenseTesterCheckoutStaysOffUntilExplicitlyEnabled() {
        IapEnvironmentGuard closed = new IapEnvironmentGuard(production(), true, false, true, false);
        assertNull(closed.resolveOrderEnvironment(IapChannel.GOOGLE_PLAY));
        IapEnvironmentGuard open = new IapEnvironmentGuard(production(), true, false, true, true);
        assertTrue(open.googleTestCheckoutAllowed());
        assertEquals("TEST", open.resolveOrderEnvironment(IapChannel.GOOGLE_PLAY));
        assertTrue(open.storeEnvironmentAccepted(IapChannel.GOOGLE_PLAY, "TEST"));
        assertFalse(open.storeEnvironmentAccepted(IapChannel.GOOGLE_PLAY, "LIVE"));
        assertFalse(open.liveCheckoutAllowed());
    }

    @Test
    void liveFlagAloneEnablesLiveWithoutTossGate() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), false, true, true);
        assertTrue(guard.liveCheckoutAllowed());
        assertEquals("LIVE", guard.resolveOrderEnvironment(IapChannel.GOOGLE_PLAY));
        assertTrue(guard.storeEnvironmentAccepted(IapChannel.APPLE_IAP, "LIVE"));
        assertTrue(guard.storeEnvironmentAccepted(IapChannel.APPLE_IAP, "TEST"));
        assertTrue(guard.storeEnvironmentAccepted(IapChannel.GOOGLE_PLAY, "TEST"));
    }

    @Test
    void appleSandboxCanBeDisabled() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), true, false, false);
        assertNull(guard.resolveOrderEnvironment(IapChannel.APPLE_IAP));
        assertFalse(guard.storeEnvironmentAccepted(IapChannel.APPLE_IAP, "TEST"));
        assertFalse(guard.channelEnabled(IapChannel.APPLE_IAP, true));
    }

    @Test
    void providerDisabledBlocksChannel() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), true, true, true);
        assertFalse(guard.channelEnabled(IapChannel.APPLE_IAP, false));
        assertTrue(guard.channelEnabled(IapChannel.APPLE_IAP, true));
    }
}
