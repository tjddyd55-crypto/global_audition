package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Production-first lookup with sandbox fallback on 4040010; ledger env comes from the signed transaction. */
class AppleStorePurchaseVerifierEnvironmentTest {

    private static final String TX = "2000000123456789";
    private static final String SKU = "credits_005";
    private final ObjectMapper mapper = new ObjectMapper();
    private final UUID user = UUID.randomUUID();
    private HttpServer prod;
    private HttpServer sandbox;
    private final AtomicInteger prodCalls = new AtomicInteger();
    private final AtomicInteger sandboxCalls = new AtomicInteger();

    @BeforeEach
    void start() throws Exception {
        prod = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        sandbox = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        prod.start();
        sandbox.start();
    }

    @AfterEach
    void stop() {
        prod.stop(0);
        sandbox.stop(0);
    }

    private static void respond(HttpServer server, AtomicInteger calls, int status, String body) {
        server.createContext("/inApps/v1/transactions/", exchange -> {
            calls.incrementAndGet();
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    private String signed(String appleEnvironment) {
        String payload = "{\"transactionId\":\"" + TX + "\",\"bundleId\":\"com.globalaudition.app\",\"productId\":\"" + SKU
                + "\",\"appAccountToken\":\"" + user + "\",\"environment\":\"" + appleEnvironment + "\"}";
        String b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return "{\"signedTransactionInfo\":\"eyJhbGciOiJFUzI1NiJ9." + b64 + ".sig\"}";
    }

    private AppleStorePurchaseVerifier verifier(boolean sandboxOnly) {
        IapAppleJwsVerifier jws = mock(IapAppleJwsVerifier.class);
        when(jws.verify(anyString())).thenReturn(true);
        AppleStoreAccessTokenProvider tokens = mock(AppleStoreAccessTokenProvider.class);
        when(tokens.bearerToken()).thenReturn("token");
        return new AppleStorePurchaseVerifier(new IapGuardProperties(), tokens, mapper, jws,
                new IapAppleJwsPayloadDecoder(mapper), "kid", "iss", "pem", sandboxOnly,
                "http://127.0.0.1:" + prod.getAddress().getPort(),
                "http://127.0.0.1:" + sandbox.getAddress().getPort());
    }

    private StorePurchaseVerification verify(AppleStorePurchaseVerifier verifier) {
        return verifier.verify(new StorePurchaseVerifier.VerifyStorePurchaseCommand(
                user, "ORD-1", SKU, TX, null, "TEST"));
    }

    @Test
    void productionTransactionIsLive() {
        respond(prod, prodCalls, 200, signed("Production"));
        respond(sandbox, sandboxCalls, 200, signed("Sandbox"));
        StorePurchaseVerification result = verify(verifier(false));
        assertTrue(result.accepted());
        assertEquals("LIVE", result.environment());
        assertEquals(0, sandboxCalls.get());
    }

    @Test
    void fallsBackToSandboxOnTransactionIdNotFound() {
        respond(prod, prodCalls, 404, "{\"errorCode\":4040010,\"errorMessage\":\"Transaction id not found.\"}");
        respond(sandbox, sandboxCalls, 200, signed("Sandbox"));
        StorePurchaseVerification result = verify(verifier(false));
        assertTrue(result.accepted());
        assertEquals("TEST", result.environment());
        assertEquals(1, prodCalls.get());
        assertEquals(1, sandboxCalls.get());
    }

    @Test
    void otherProductionErrorsDoNotFallBack() {
        respond(prod, prodCalls, 500, "{}");
        respond(sandbox, sandboxCalls, 200, signed("Sandbox"));
        StorePurchaseVerification result = verify(verifier(false));
        assertFalse(result.accepted());
        assertEquals("APPLE_VERIFY_HTTP_500", result.failureCode());
        assertEquals(0, sandboxCalls.get());
    }

    @Test
    void unreleasedAppProduction401FallsBackToSandboxAsTest() {
        respond(prod, prodCalls, 401, "");
        respond(sandbox, sandboxCalls, 200, signed("Sandbox"));
        StorePurchaseVerification result = verify(verifier(false));
        assertTrue(result.accepted());
        assertEquals("TEST", result.environment());
    }

    @Test
    void production401NeverYieldsLiveFromSandbox() {
        respond(prod, prodCalls, 401, "");
        respond(sandbox, sandboxCalls, 200, signed("Production"));
        StorePurchaseVerification result = verify(verifier(false));
        assertFalse(result.accepted());
        assertEquals("APPLE_ENVIRONMENT_MISMATCH", result.failureCode());
    }

    @Test
    void rejectsEnvironmentMismatchBetweenEndpointAndPayload() {
        respond(prod, prodCalls, 404, "{\"errorCode\":4040010}");
        respond(sandbox, sandboxCalls, 200, signed("Production"));
        StorePurchaseVerification result = verify(verifier(false));
        assertFalse(result.accepted());
        assertEquals("APPLE_ENVIRONMENT_MISMATCH", result.failureCode());
    }

    @Test
    void sandboxOnlyModeSkipsProduction() {
        respond(prod, prodCalls, 200, signed("Production"));
        respond(sandbox, sandboxCalls, 200, signed("Sandbox"));
        StorePurchaseVerification result = verify(verifier(true));
        assertTrue(result.accepted());
        assertEquals("TEST", result.environment());
        assertEquals(0, prodCalls.get());
    }
}
