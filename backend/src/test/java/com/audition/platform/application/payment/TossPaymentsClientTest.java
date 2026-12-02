package com.audition.platform.application.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class TossPaymentsClientTest {

    @Test
    void idempotencyKeysAreDeterministicPerOrder() {
        assertEquals("toss-confirm-ORD-1", TossPaymentsClient.idempotencyConfirm("ORD-1"));
        assertEquals(
                TossPaymentsClient.idempotencyCancel("pk-1", "refund", 100L),
                TossPaymentsClient.idempotencyCancel("pk-1", "refund", 100L));
        assertNotEquals(
                TossPaymentsClient.idempotencyCancel("pk-1", "refund", 100L),
                TossPaymentsClient.idempotencyCancel("pk-1", "refund", 50L));
    }

    @Test
    void clientConstructs() {
        new TossPaymentsClient(new ObjectMapper());
    }
}