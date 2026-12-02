package com.audition.platform.application.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * PayPal REST API base URL resolution. Production must not use sandbox hosts (fail-closed at startup).
 */
@Component
public class PayPalApiProperties {

    public static final String SANDBOX_HOST = "api-m.sandbox.paypal.com";
    public static final String LIVE_HOST = "api-m.paypal.com";

    private final String configuredBase;
    private final String mode;

    public PayPalApiProperties(
            @Value("${app.payment.paypal.api-base:}") String configuredBase,
            @Value("${app.payment.paypal.mode:sandbox}") String mode) {
        this.configuredBase = configuredBase == null ? "" : configuredBase.trim();
        this.mode = mode == null ? "sandbox" : mode.trim().toLowerCase();
    }

    public String resolveApiBase(boolean liveEnvironment) {
        if (!configuredBase.isBlank()) {
            return normalizeBase(configuredBase);
        }
        if (liveEnvironment || "live".equals(mode)) {
            return "https://" + LIVE_HOST;
        }
        return "https://" + SANDBOX_HOST;
    }

    public boolean configuredBaseUsesSandboxHost() {
        if (configuredBase.isBlank()) {
            return !"live".equals(mode);
        }
        return configuredBase.toLowerCase().contains(SANDBOX_HOST);
    }

    private static String normalizeBase(String raw) {
        String trimmed = raw.replaceAll("/+$", "");
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        return "https://" + trimmed;
    }
}