package com.audition.platform.application.payment;

import com.audition.platform.domain.payment.PlatformPaymentSettings;
import com.audition.platform.domain.payment.PlatformPaymentSettingsRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CustomerPaymentLinkFeature {

    private final PlatformPaymentSettingsRepository paymentSettings;
    private final boolean envEnabled;

    public CustomerPaymentLinkFeature(
            PlatformPaymentSettingsRepository paymentSettings,
            @Value("${app.payment.customer-payment-link.enabled:false}") boolean envEnabled) {
        this.paymentSettings = paymentSettings;
        this.envEnabled = envEnabled;
    }

    public boolean envEnabled() {
        return envEnabled;
    }

    public boolean dbEnabled() {
        return paymentSettings.findById((short) 1).map(PlatformPaymentSettings::isCustomerPaymentLinkEnabled).orElse(false);
    }

    public boolean operational() {
        return envEnabled && dbEnabled();
    }
}