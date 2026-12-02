package com.audition.platform.application.payment;

import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayCommand;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayContext;
import com.audition.platform.application.payment.gateway.GatewayTypes.Outcome;
import com.audition.platform.application.payment.gateway.PayPalAdapter;
import com.audition.platform.application.payment.gateway.PaymentGatewayException;
import com.audition.platform.domain.payment.PaymentOrder;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayPalAdapterTest {

    private static PayPalAdapter adapter() {
        return new PayPalAdapter(
                new ObjectMapper(),
                new PayPalApiProperties("", "sandbox"),
                new PayPalStartupGuard(new PaymentEnvironmentGuard(new org.springframework.mock.env.MockEnvironment()), new PayPalApiProperties("", "sandbox")),
                "");
    }

    @Test
    void missingSandboxCredentialsDoNotConfirm() {
        PayPalAdapter adapter = adapter();
        assertTrue(adapter.implemented());
        assertFalse(adapter.capabilities().isEmpty());
        PaymentOrder order = new PaymentOrder();
        order.setOrderNo("ORD-PAYPAL");
        order.setChargeAmountMinor(100L);
        order.setChargeCurrency("USD");
        GatewayContext empty = new GatewayContext("PAYPAL", "TEST", null, null, null, null);
        assertThrows(PaymentGatewayException.class, () -> adapter.createSession(order, empty));
        assertThrows(PaymentGatewayException.class,
                () -> adapter.confirm(order, new GatewayCommand("SUCCESS", 100L, "ORDER", null, 0), empty));
    }

    @Test
    void parseCaptureConfirmExtractsCaptureId() throws Exception {
        String json = """
                {"status":"COMPLETED","purchase_units":[{"payments":{"captures":[{"id":"CAP-123"}]}}]}
                """;
        var node = new ObjectMapper().readTree(json);
        var confirm = PayPalAdapter.parseCaptureConfirm(node, "ORDER-1");
        assertEquals(Outcome.PAID, confirm.outcome());
        assertEquals("CAP-123", confirm.providerTxId());
    }

    @Test
    void minorToDecimalRespectsUsdScale() {
        assertEquals("1.00", PayPalAdapter.minorToDecimal(100L, "USD"));
    }

    @Test
    void refundRequiresCaptureId() {
        PayPalAdapter adapter = adapter();
        PaymentOrder order = new PaymentOrder();
        order.setChargeAmountMinor(100L);
        order.setChargeCurrency("USD");
        GatewayContext ctx = new GatewayContext("PAYPAL", "TEST", "id", "cid", "secret", null, "wh");
        assertThrows(PaymentGatewayException.class,
                () -> adapter.refund(order, new GatewayCommand(null, null, null, "idem", 50), ctx));
    }
}
