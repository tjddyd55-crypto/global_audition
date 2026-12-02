package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

/**
 * Validates Google Pub/Sub push Authorization bearer tokens (OIDC JWT). Fail-closed when configured for production.
 *
 * <p>Checks for a Google-signed token: RS256 signature against Google's JWKS, {@code exp}/{@code nbf} (60s skew),
 * issuer {@code https://accounts.google.com} (or {@code accounts.google.com}), and the configured audience. The JWT
 * {@code aud} claim is a <em>list</em> in nimbus (even for a single value), so it is compared by exact membership
 * on {@link JWTClaimsSet#getAudience()}, never by stringifying the raw claim. When
 * {@code GOOGLE_PUBSUB_PUSH_SERVICE_ACCOUNT_EMAIL} is set, the token {@code email} must equal it (case-insensitive)
 * and {@code email_verified} must be true.
 */
@Component
public class GooglePubSubPushAuth {

    public static final String TEST_RTDN_PREFIX = "TEST-RTDN:";

    private final IapGuardProperties iapProperties;
    private final PaymentEnvironmentGuard paymentGuard;
    private static final String GOOGLE_JWKS_URL = "https://www.googleapis.com/oauth2/v3/certs";
    private static final String BEARER = "Bearer ";

    private final String audience;
    private final String pushServiceAccountEmail;
    private final ConfigurableJWTProcessor<SecurityContext> oidcProcessor;

    @Autowired
    public GooglePubSubPushAuth(
            IapGuardProperties iapProperties,
            PaymentEnvironmentGuard paymentGuard,
            @Value("${GOOGLE_PUBSUB_AUDIENCE:}") String audience,
            @Value("${GOOGLE_PUBSUB_PUSH_SERVICE_ACCOUNT_EMAIL:}") String pushServiceAccountEmail) {
        this(iapProperties, paymentGuard, audience, pushServiceAccountEmail, googleJwkSource());
    }

    /** Test seam: inject the JWKS source (production uses Google's certs, cached and rate limited). */
    GooglePubSubPushAuth(
            IapGuardProperties iapProperties,
            PaymentEnvironmentGuard paymentGuard,
            String audience,
            String pushServiceAccountEmail,
            JWKSource<SecurityContext> jwkSource) {
        this.iapProperties = iapProperties;
        this.paymentGuard = paymentGuard;
        this.audience = audience == null ? "" : audience.trim();
        this.pushServiceAccountEmail =
                pushServiceAccountEmail == null ? "" : pushServiceAccountEmail.trim();
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource));
        this.oidcProcessor = processor;
    }

    private static JWKSource<SecurityContext> googleJwkSource() {
        try {
            return JWKSourceBuilder.create(
                            new URL(GOOGLE_JWKS_URL), new DefaultResourceRetriever(5000, 5000, 51200))
                    .retrying(true)
                    .outageTolerant(true)
                    .build();
        } catch (java.net.MalformedURLException ex) {
            throw new IllegalStateException(ex);
        }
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
        if (authorization == null || !authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            return false;
        }
        String token = authorization.substring(BEARER.length()).trim();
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
            // Signature (RS256 only, key by kid from Google JWKS) + exp/nbf with default 60s clock skew.
            JWTClaimsSet claims = oidcProcessor.process(jwt, null);
            List<String> aud = claims.getAudience();
            if (aud == null || !aud.contains(audience)) {
                return false;
            }
            String iss = claims.getIssuer();
            if (iss == null || !(iss.equals("https://accounts.google.com") || iss.equals("accounts.google.com"))) {
                return false;
            }
            if (claims.getExpirationTime() == null) {
                return false;
            }
            if (!pushServiceAccountEmail.isBlank()) {
                String email = claims.getStringClaim("email");
                if (email == null || !pushServiceAccountEmail.equalsIgnoreCase(email)) {
                    return false;
                }
                if (!Boolean.TRUE.equals(claims.getBooleanClaim("email_verified"))) {
                    return false;
                }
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