package com.audition.platform.application.iap;

import java.util.UUID;

/**
 * Public runtime must not open Play checkout to every Android user when only the
 * license-tester flag is on. Testers are admitted only through the allowlist.
 */
public final class GooglePlayCheckoutAccess {

    private GooglePlayCheckoutAccess() {
    }

    public static boolean publicCheckoutAllowed(IapEnvironmentGuard guard) {
        return guard.liveCheckoutAllowed() || guard.testCheckoutAllowed();
    }

    public static boolean userCheckoutAllowed(
            IapEnvironmentGuard guard,
            IapGoogleTestCheckoutAllowlist allowlist,
            UUID userId) {
        if (publicCheckoutAllowed(guard)) {
            return true;
        }
        return guard.googleTestCheckoutAllowed() && allowlist.allows(userId);
    }
}
