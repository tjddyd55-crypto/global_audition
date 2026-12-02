package com.audition.platform.application.payment;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Blocks PayPal paid execution in production when sandbox API is configured.
 */
@Component
public class PayPalStartupGuard {

    private static final Logger log = LoggerFactory.getLogger(PayPalStartupGuard.class);

    private final PaymentEnvironmentGuard paymentGuard;
    private final PayPalApiProperties apiProperties;
    private volatile boolean productionSandboxBlocked;

    public PayPalStartupGuard(PaymentEnvironmentGuard paymentGuard, PayPalApiProperties apiProperties) {
        this.paymentGuard = paymentGuard;
        this.apiProperties = apiProperties;
    }

    @PostConstruct
    void validate() {
        if (paymentGuard.production() && apiProperties.configuredBaseUsesSandboxHost()) {
            productionSandboxBlocked = true;
            log.error(
                    "[payment] Production is configured with PayPal sandbox API (app.payment.paypal.api-base or mode=sandbox). "
                            + "PayPal capture/refund/order calls are blocked until LIVE API is configured.");
        }
    }

    public boolean productionSandboxBlocked() {
        return productionSandboxBlocked;
    }

    public void assertPayPalExecutionAllowed() {
        if (productionSandboxBlocked) {
            throw new com.audition.platform.application.payment.gateway.PaymentGatewayException(
                    "PAYPAL_SANDBOX_BLOCKED_IN_PRODUCTION");
        }
    }
}