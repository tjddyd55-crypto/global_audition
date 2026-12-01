package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Fail-closed gates for native store checkout. LIVE requires explicit operator approval.
 */
@Component
public class IapEnvironmentGuard {

    private final PaymentEnvironmentGuard paymentGuard;
    private final boolean testEnabled;
    private final boolean liveEnabled;

    public IapEnvironmentGuard(
            PaymentEnvironmentGuard paymentGuard,
            @Value("${app.iap.test.enabled:true}") boolean testEnabled,
            @Value("${app.iap.live.enabled:false}") boolean liveEnabled) {
        this.paymentGuard = paymentGuard;
        this.testEnabled = testEnabled;
        this.liveEnabled = liveEnabled;
    }

    public boolean testCheckoutAllowed() {
        if (paymentGuard.production()) {
            return false;
        }
        return testEnabled;
    }

    public boolean liveCheckoutAllowed() {
        return liveEnabled && paymentGuard.liveExecutionAllowed();
    }

    public String resolveOrderEnvironment(boolean preferLive) {
        if (preferLive && liveCheckoutAllowed()) {
            return "LIVE";
        }
        if (testCheckoutAllowed()) {
            return "TEST";
        }
        return null;
    }

    public boolean channelEnabled(IapChannel channel, boolean providerEnabled) {
        if (!providerEnabled) {
            return false;
        }
        return resolveOrderEnvironment(false) != null || resolveOrderEnvironment(true) != null;
    }
}