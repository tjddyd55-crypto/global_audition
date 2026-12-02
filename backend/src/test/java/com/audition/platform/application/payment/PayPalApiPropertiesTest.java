package com.audition.platform.application.payment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayPalApiPropertiesTest {

    @Test
    void sandboxModeUsesSandboxHost() {
        var props = new PayPalApiProperties("", "sandbox");
        assertTrue(props.configuredBaseUsesSandboxHost());
        assertTrue(props.resolveApiBase(false).contains("sandbox"));
    }

    @Test
    void liveModeDoesNotUseSandboxHost() {
        var props = new PayPalApiProperties("", "live");
        assertFalse(props.configuredBaseUsesSandboxHost());
        assertTrue(props.resolveApiBase(true).contains("api-m.paypal.com"));
    }

    @Test
    void explicitSandboxBaseIsDetectedInProduction() {
        var props = new PayPalApiProperties("https://api-m.sandbox.paypal.com", "live");
        assertTrue(props.configuredBaseUsesSandboxHost());
    }
}