package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GooglePlayCheckoutAccessTest {

    private static PaymentEnvironmentGuard production() {
        return new PaymentEnvironmentGuard(new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production"));
    }

    @Test
    void testFlagAloneDoesNotOpenPublicPlayCheckout() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), true, false, true, true);
        assertTrue(guard.googleTestCheckoutAllowed());
        assertFalse(GooglePlayCheckoutAccess.publicCheckoutAllowed(guard));
    }

    @Test
    void allowlistedUserMayUseTestCheckoutWhenFlagIsOn() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), true, false, true, true);
        UUID tester = UUID.randomUUID();
        IapGoogleTestCheckoutAllowlist allowlist = new IapGoogleTestCheckoutAllowlist(tester.toString());
        assertTrue(GooglePlayCheckoutAccess.userCheckoutAllowed(guard, allowlist, tester));
        assertFalse(GooglePlayCheckoutAccess.userCheckoutAllowed(guard, allowlist, UUID.randomUUID()));
    }

    @Test
    void emptyAllowlistKeepsTestCheckoutClosed() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), true, false, true, true);
        IapGoogleTestCheckoutAllowlist allowlist = new IapGoogleTestCheckoutAllowlist("");
        assertFalse(GooglePlayCheckoutAccess.userCheckoutAllowed(guard, allowlist, UUID.randomUUID()));
    }

    @Test
    void liveCheckoutStaysOpenToSignedInUsersWithoutAllowlist() {
        IapEnvironmentGuard guard = new IapEnvironmentGuard(production(), true, true, true, false);
        IapGoogleTestCheckoutAllowlist allowlist = new IapGoogleTestCheckoutAllowlist("");
        assertTrue(GooglePlayCheckoutAccess.publicCheckoutAllowed(guard));
        assertTrue(GooglePlayCheckoutAccess.userCheckoutAllowed(guard, allowlist, UUID.randomUUID()));
    }
}
