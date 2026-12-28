package com.audition.platform.application.social;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Google / Apple ID 토큰을 공식 JWKS 로 검증한다. 클라이언트 ID 가 없으면 닫힌 채로 거절한다.
 */
@Component
public class SocialIdTokenVerifier {
    static final String GOOGLE_JWKS = "https://www.googleapis.com/oauth2/v3/certs";
    static final String APPLE_JWKS = "https://appleid.apple.com/auth/keys";
    private static final String APPLE_RELAY_SUFFIX = "@privaterelay.appleid.com";

    private final SocialLoginProperties properties;
    private final ConfigurableJWTProcessor<SecurityContext> googleProcessor;
    private final ConfigurableJWTProcessor<SecurityContext> appleProcessor;

    @Autowired
    public SocialIdTokenVerifier(SocialLoginProperties properties) {
        this(properties, remoteJwks(GOOGLE_JWKS), remoteJwks(APPLE_JWKS));
    }

    SocialIdTokenVerifier(
            SocialLoginProperties properties,
            JWKSource<SecurityContext> googleJwks,
            JWKSource<SecurityContext> appleJwks) {
        this.properties = properties;
        this.googleProcessor = processor(googleJwks);
        this.appleProcessor = processor(appleJwks);
    }

    public VerifiedSocialIdentity verify(SocialProvider provider, String idToken, String nonce, String fullName) {
        if (provider == null || idToken == null || idToken.isBlank()) {
            throw unauthorized();
        }
        if (provider == SocialProvider.FACEBOOK || properties.audiences(provider).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SOCIAL_LOGIN_NOT_CONFIGURED");
        }
        JWTClaimsSet claims = parse(provider, idToken);
        assertIssuer(provider, claims);
        assertAudience(provider, claims);
        assertExpiry(claims);
        assertNonce(provider, claims, nonce);
        String subject = claims.getSubject();
        if (subject == null || subject.isBlank()) {
            throw unauthorized();
        }
        return identity(provider, claims, fullName);
    }

    private JWTClaimsSet parse(SocialProvider provider, String idToken) {
        try {
            ConfigurableJWTProcessor<SecurityContext> processor =
                    provider == SocialProvider.GOOGLE ? googleProcessor : appleProcessor;
            return processor.process(idToken, null);
        } catch (Exception ex) {
            throw unauthorized();
        }
    }

    private void assertIssuer(SocialProvider provider, JWTClaimsSet claims) {
        String iss = claims.getIssuer();
        boolean ok = provider == SocialProvider.GOOGLE
                ? "https://accounts.google.com".equals(iss) || "accounts.google.com".equals(iss)
                : "https://appleid.apple.com".equals(iss);
        if (!ok) {
            throw unauthorized();
        }
    }

    private void assertAudience(SocialProvider provider, JWTClaimsSet claims) {
        List<String> audience = claims.getAudience();
        if (audience == null || audience.isEmpty()) {
            throw unauthorized();
        }
        boolean match = audience.stream().anyMatch(properties.audiences(provider)::contains);
        if (!match) {
            throw unauthorized();
        }
    }

    private void assertExpiry(JWTClaimsSet claims) {
        Date exp = claims.getExpirationTime();
        if (exp == null || exp.toInstant().isBefore(Instant.now().minusSeconds(60))) {
            throw unauthorized();
        }
    }

    private void assertNonce(SocialProvider provider, JWTClaimsSet claims, String nonce) {
        if (provider != SocialProvider.APPLE || nonce == null || nonce.isBlank()) {
            return;
        }
        Object claim = claims.getClaim("nonce");
        if (claim == null) {
            throw unauthorized();
        }
        String expected = sha256Hex(nonce);
        String actual = String.valueOf(claim);
        if (!expected.equalsIgnoreCase(actual) && !nonce.equals(actual)) {
            throw unauthorized();
        }
    }

    private VerifiedSocialIdentity identity(SocialProvider provider, JWTClaimsSet claims, String fullName) {
        String email = stringClaim(claims, "email");
        if (email != null) {
            email = email.trim().toLowerCase(Locale.ROOT);
        }
        boolean verified = emailVerified(provider, claims, email);
        boolean relay = email != null && email.endsWith(APPLE_RELAY_SUFFIX);
        String name = fullName == null || fullName.isBlank() ? stringClaim(claims, "name") : fullName.trim();
        return new VerifiedSocialIdentity(provider, claims.getSubject(), email, verified, relay, name);
    }

    private static boolean emailVerified(SocialProvider provider, JWTClaimsSet claims, String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        Object raw = claims.getClaim("email_verified");
        if (raw instanceof Boolean bool) {
            return bool;
        }
        if (raw != null) {
            return "true".equalsIgnoreCase(String.valueOf(raw));
        }
        return provider == SocialProvider.APPLE;
    }

    private static String stringClaim(JWTClaimsSet claims, String name) {
        Object value = claims.getClaim(name);
        return value == null ? null : String.valueOf(value);
    }

    private static ConfigurableJWTProcessor<SecurityContext> processor(JWKSource<SecurityContext> jwkSource) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource));
        return processor;
    }

    private static JWKSource<SecurityContext> remoteJwks(String url) {
        try {
            return JWKSourceBuilder.create(new URL(url), new DefaultResourceRetriever(5000, 5000, 51200))
                    .retrying(true)
                    .outageTolerant(true)
                    .build();
        } catch (java.net.MalformedURLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static String sha256Hex(String nonce) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(nonce.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "SOCIAL_TOKEN_INVALID");
    }
}
