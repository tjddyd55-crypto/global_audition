package com.audition.platform.application.payment.gateway;

import com.audition.platform.application.payment.TossPaymentsClient;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayContext;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayWebhook;
import com.audition.platform.application.payment.gateway.GatewayTypes.WebhookDelivery;
import com.audition.platform.application.payment.gateway.GatewayTypes.Outcome;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TossPaymentsAdapterTest {

    private final TossPaymentsAdapter adapter = new TossPaymentsAdapter(new TossPaymentsClient(new ObjectMapper()), new ObjectMapper());

    @Test
    void verifiesOfficialTossWebhookSignature() {
        String secret = "whsec_test";
        String body = "{\"eventId\":\"evt-1\",\"data\":{\"orderId\":\"ORD-1\",\"status\":\"DONE\",\"paymentKey\":\"pk-1\"}}";
        String time = Instant.now().toString();
        String expected = hmac(body + ":" + time, secret);
        String header = "v1:" + expected + ",v0:ignored";
        WebhookDelivery delivery = new WebhookDelivery(null, header, time, "tx-1");
        GatewayContext context = new GatewayContext("TOSS", "TEST", null, null, null, secret);

        GatewayWebhook webhook = adapter.verifyWebhook(body, delivery, context);
        assertTrue(webhook.signatureValid());
        assertEquals("evt-1", webhook.eventId());
        assertEquals("ORD-1", webhook.orderNo());
        assertEquals(Outcome.PAID, webhook.outcome());
    }

    @Test
    void rejectsStaleTransmissionTime() {
        String secret = "whsec_test";
        String body = "{}";
        String time = Instant.parse("2020-01-01T00:00:00Z").toString();
        WebhookDelivery delivery = new WebhookDelivery(null, "v1:bad", time, "tx-old");
        assertFalse(TossPaymentsAdapter.verifyTossSignature(body, delivery, secret));
    }

    private static String hmac(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}