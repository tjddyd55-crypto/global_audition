package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Fail-closed gates for native store checkout.
 *
 * <ul>
 *   <li>LIVE (real-money) store checkout requires {@code APP_IAP_LIVE_ENABLED=true}. It is independent of the
 *       Toss/PG live gate; per-channel provider enablement and a configured verifier are checked by callers.</li>
 *   <li>TEST checkout with synthetic tokens is never available in production.</li>
 *   <li>Apple sandbox transactions (App Review, TestFlight, sandbox testers) are verified against Apple and
 *       recorded as TEST, even in production, unless {@code APP_IAP_APPLE_SANDBOX_ENABLED=false}. They never
 *       enable real-money checkout.</li>
 *   <li>Google Play license-tester purchases are recorded as TEST from Play {@code purchaseType=0}. Production
 *       checkout for those purchases stays off unless {@code APP_IAP_GOOGLE_TEST_CHECKOUT_ENABLED=true}.
 *       Real-money Play purchases still require {@code APP_IAP_LIVE_ENABLED=true}.</li>
 * </ul>
 */
@Component
public class IapEnvironmentGuard {

    public static final String ENV_TEST = "TEST";
    public static final String ENV_LIVE = "LIVE";

    private final PaymentEnvironmentGuard paymentGuard;
    private final boolean testEnabled;
    private final boolean liveEnabled;
    private final boolean appleSandboxEnabled;
    private final boolean googleTestCheckoutEnabled;

    public IapEnvironmentGuard(PaymentEnvironmentGuard paymentGuard, boolean testEnabled, boolean liveEnabled) {
        this(paymentGuard, testEnabled, liveEnabled, true, false);
    }

    public IapEnvironmentGuard(
            PaymentEnvironmentGuard paymentGuard,
            boolean testEnabled,
            boolean liveEnabled,
            boolean appleSandboxEnabled) {
        this(paymentGuard, testEnabled, liveEnabled, appleSandboxEnabled, false);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public IapEnvironmentGuard(
            PaymentEnvironmentGuard paymentGuard,
            @Value("${app.iap.test.enabled:true}") boolean testEnabled,
            @Value("${app.iap.live.enabled:false}") boolean liveEnabled,
            @Value("${app.iap.apple.sandbox.enabled:true}") boolean appleSandboxEnabled,
            @Value("${app.iap.google.test-checkout.enabled:false}") boolean googleTestCheckoutEnabled) {
        this.paymentGuard = paymentGuard;
        this.testEnabled = testEnabled;
        this.liveEnabled = liveEnabled;
        this.appleSandboxEnabled = appleSandboxEnabled;
        this.googleTestCheckoutEnabled = googleTestCheckoutEnabled;
    }

    public boolean testCheckoutAllowed() {
        if (paymentGuard.production()) {
            return false;
        }
        return testEnabled;
    }

    /** Real-money store checkout. Gated only by the explicit IAP live flag (not by Toss/PG live). */
    public boolean liveCheckoutAllowed() {
        return liveEnabled;
    }

    /** Apple sandbox (App Review / TestFlight) transactions may be verified and recorded as TEST. */
    public boolean appleSandboxAllowed() {
        return appleSandboxEnabled;
    }

    /**
     * Production Google Play checkout limited to license-tester purchases. Default false so general users
     * never see Play Billing until live checkout is approved.
     */
    public boolean googleTestCheckoutAllowed() {
        return googleTestCheckoutEnabled && !liveCheckoutAllowed();
    }

    /** True when a store checkout can start for the channel in any environment (TEST or LIVE). */
    public boolean checkoutAllowed(IapChannel channel) {
        return resolveOrderEnvironment(channel) != null;
    }

    /**
     * Provisional order environment. Apple orders are re-tagged at verification time from the signed transaction
     * environment (Sandbox → TEST, Production → LIVE).
     */
    public String resolveOrderEnvironment(IapChannel channel) {
        if (liveCheckoutAllowed()) {
            return ENV_LIVE;
        }
        if (testCheckoutAllowed()) {
            return ENV_TEST;
        }
        if (channel == IapChannel.APPLE_IAP && appleSandboxAllowed()) {
            return ENV_TEST;
        }
        if (channel == IapChannel.GOOGLE_PLAY && googleTestCheckoutAllowed()) {
            return ENV_TEST;
        }
        return null;
    }

    public String resolveOrderEnvironment(boolean preferLive) {
        if (preferLive && liveCheckoutAllowed()) {
            return ENV_LIVE;
        }
        if (testCheckoutAllowed()) {
            return ENV_TEST;
        }
        return null;
    }

    /**
     * Whether a verified store transaction in {@code storeEnvironment} (TEST/LIVE) may grant credits.
     * LIVE always requires the explicit live flag. TEST requires non-production test checkout, Apple sandbox
     * acceptance, or a Google Play license-tester purchase.
     */
    public boolean storeEnvironmentAccepted(IapChannel channel, String storeEnvironment) {
        if (ENV_LIVE.equals(storeEnvironment)) {
            return liveCheckoutAllowed();
        }
        if (ENV_TEST.equals(storeEnvironment)) {
            if (testCheckoutAllowed()) {
                return true;
            }
            if (channel == IapChannel.APPLE_IAP && appleSandboxAllowed()) {
                return true;
            }
            // License-tester purchases stay TEST even after live checkout is enabled.
            return channel == IapChannel.GOOGLE_PLAY && (googleTestCheckoutEnabled || liveCheckoutAllowed());
        }
        return false;
    }

    public boolean channelEnabled(IapChannel channel, boolean providerEnabled) {
        if (!providerEnabled) {
            return false;
        }
        return checkoutAllowed(channel);
    }
}
