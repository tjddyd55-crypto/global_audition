package com.audition.platform.application.iap;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IapAppleJwsChainValidatorTest {

    private static final String PAYLOAD = "{\"transactionId\":\"tx-it\",\"productId\":\"credits_3\"}";

    @Test
    void acceptsValidTestCaChain() throws Exception {
        var chain = TestAppleJwsChainSupport.buildChain(
                Instant.now().minus(1, ChronoUnit.HOURS),
                Instant.now().plus(30, ChronoUnit.DAYS));
        IapAppleJwsChainValidator validator =
                new IapAppleJwsChainValidator(TestAppleJwsChainSupport.trustAnchors(chain));
        String jws = TestAppleJwsChainSupport.mintEs256Jws(chain, PAYLOAD);
        assertTrue(validator.verifyProductionJws(jws));
    }

    @Test
    void rejectsForgedSignature() throws Exception {
        var chain = TestAppleJwsChainSupport.buildChain(
                Instant.now().minus(1, ChronoUnit.HOURS),
                Instant.now().plus(30, ChronoUnit.DAYS));
        IapAppleJwsChainValidator validator =
                new IapAppleJwsChainValidator(TestAppleJwsChainSupport.trustAnchors(chain));
        String jws = TestAppleJwsChainSupport.mintTamperedJws(chain, PAYLOAD);
        assertFalse(validator.verifyProductionJws(jws));
    }

    @Test
    void rejectsExpiredLeaf() throws Exception {
        var chain = TestAppleJwsChainSupport.buildChain(
                Instant.now().minus(60, ChronoUnit.DAYS),
                Instant.now().minus(1, ChronoUnit.DAYS));
        IapAppleJwsChainValidator validator =
                new IapAppleJwsChainValidator(TestAppleJwsChainSupport.trustAnchors(chain));
        String jws = TestAppleJwsChainSupport.mintEs256Jws(chain, PAYLOAD);
        assertFalse(validator.verifyProductionJws(jws));
    }

    @Test
    void appleRootG3TrustStoreLoads() {
        assertTrue(new IapAppleJwsChainValidator().verifyProductionJws("not-a-jws") == false);
    }
}