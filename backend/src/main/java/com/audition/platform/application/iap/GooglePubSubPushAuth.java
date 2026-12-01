package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.proc.JWSKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Validates Google Pub/Sub push Authorization bearer tokens (OIDC JWT). Fail-closed when configured for production.
 */
@Component
public class GooglePubSubPushAuth {

    public static final String TEST_RTDN_PREFIX = "TEST-RTDN:";

    private final IapGuardProperties iapProperties;
    private final PaymentEnvironmentGuard paymentGuard;
    private final String audience;
    private final String pushServiceAccountEmail;

    public GooglePubSubPushAuth(
            IapGuardProperties iapProperties,
            PaymentEnvironmentGuard paymentGuard,
            @Value("${GOOGLE_PUBSUB_AUDIENCE:}") String audience,
            @Value("${GOOGLE_PUBSUB_PUSH_SERVICE_ACCOUNT_EMAIL:}") String pushServiceAccountEmail) {
        this.iapProperties = iapProperties;
        this.paymentGuard = paymentGuard;
        this.audience = audience == null ? "" : audience.trim();
        this.pushServiceAccountEmail =
                pushServiceAccountEmail == null ? "" : pushServiceAccountEmail.trim();
    }

    public boolean pushAuthRequired() {
        if (!audience.isBlank()) {
            return true;
        }
        return paymentGuard.production() || iapProperties.isLiveEnabled();
    }

    public boolean verifyAuthorization(String authorization) {
        if (!pushAuthRequired()) {
            return true;
        }
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return false;
        }
        String token = authorization.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            return false;
        }
        if (token.startsWith(TEST_RTDN_PREFIX)) {
            return verifyTestRtdn(token);
        }
        return verifyGoogleOidc(token);
    }

    private boolean verifyTestRtdn(String token) {
        if (paymentGuard.production() || iapProperties.isLiveEnabled()) {
            return false;
        }
        if (!iapProperties.isTestVerifierEnabled()
                || iapProperties.getTestSigningSecret() == null
                || iapProperties.getTestSigningSecret().isBlank()) {
            return false;
        }
        String body = token.substring(TEST_RTDN_PREFIX.length());
        int dot = body.lastIndexOf('.');
        if (dot < 0) {
            return false;
        }
        String payload = body.substring(0, dot);
        String sig = body.substring(dot + 1);
        return constantTimeEquals(sig, hmac(payload));
    }

    public static String mintTestRtdnAuth(String audienceClaim, String signingSecret) {
        try {
            String payload = "{\"aud\":\"" + audienceClaim + "\",\"iat\":" + Instant.now().getEpochSecond() + "}";
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String sig = HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
            return TEST_RTDN_PREFIX + payload + "." + sig;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private boolean verifyGoogleOidc(String jwt) {
        if (audience.isBlank()) {
            return false;
        }
        try {
            SignedJWT signed = SignedJWT.parse(jwt);
            JWSHeader header = signed.getHeader();
            if (!JWSAlgorithm.RS256.equals(header.getAlgorithm())) {
                return false;
            }
            ConfigurableJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
            JWSKeySelector<SecurityContext> selector =
                    com.nimbusds.jose.proc.JWSAlgorithmFamilyJWSKeySelector.fromJWKSetURL(
                            new URL("https://www.googleapis.com/oauth2/v3/certs"));
            processor.setJWSKeySelector(selector);
            var claims = processor.process(jwt, null);
            Object aud = claims.getClaim("aud");
            if (aud == null || !audience.equals(String.valueOf(aud))) {
                return false;
            }
            String iss = claims.getIssuer();
            if (iss == null || !(iss.equals("https://accounts.google.com") || iss.equals("accounts.google.com"))) {
                return false;
            }
            if (!pushServiceAccountEmail.isBlank()) {
                String email = claims.getStringClaim("email");
                if (email == null || !pushServiceAccountEmail.equalsIgnoreCase(email)) {
                    return false;
                }
            }
            Instant exp = claims.getExpirationTime().toInstant();
            if (exp.isBefore(Instant.now())) {
                return false;
            }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private String hmac(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(iapProperties.getTestSigningSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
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