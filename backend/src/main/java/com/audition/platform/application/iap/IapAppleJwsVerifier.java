package com.audition.platform.application.iap;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Production JWS: {@link IapAppleJwsChainValidator} (x5c → Apple Root CA - G3). Dev/CI: {@link #TEST_JWS_PREFIX} HMAC.
 */
@Component
public class IapAppleJwsVerifier {

    public static final String TEST_JWS_PREFIX = "TEST-JWS.";

    private final IapGuardProperties properties;
    private final IapEnvironmentGuard environmentGuard;
    private final com.audition.platform.application.payment.PaymentEnvironmentGuard paymentGuard;
    private final IapAppleJwsChainValidator chainValidator;

    public IapAppleJwsVerifier(
            IapGuardProperties properties,
            IapEnvironmentGuard environmentGuard,
            com.audition.platform.application.payment.PaymentEnvironmentGuard paymentGuard,
            IapAppleJwsChainValidator chainValidator) {
        this.properties = properties;
        this.environmentGuard = environmentGuard;
        this.paymentGuard = paymentGuard;
        this.chainValidator = chainValidator;
    }

    public boolean verify(String jws) {
        if (jws == null || jws.isBlank()) {
            return false;
        }
        if (jws.startsWith(TEST_JWS_PREFIX)) {
            return verifyTestJws(jws);
        }
        return chainValidator.verifyProductionJws(jws);
    }

    private boolean verifyTestJws(String jws) {
        if (!testSigningAllowed()) {
            return false;
        }
        String body = jws.substring(TEST_JWS_PREFIX.length());
        int dot = body.lastIndexOf('.');
        if (dot < 0) {
            return false;
        }
        String payload = body.substring(0, dot);
        String sig = body.substring(dot + 1);
        return constantTimeEquals(sig, hmac(payload));
    }

    public String mintTestJws(String payloadJson) {
        String sig = hmac(payloadJson);
        return TEST_JWS_PREFIX + payloadJson + "." + sig;
    }

    private boolean testSigningAllowed() {
        return properties.isTestVerifierEnabled()
                && !paymentGuard.production()
                && environmentGuard.testCheckoutAllowed()
                && properties.getTestSigningSecret() != null
                && !properties.getTestSigningSecret().isBlank();
    }

    private String hmac(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.getTestSigningSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }
}