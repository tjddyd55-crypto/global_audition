package com.audition.platform.application.iap;

import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class AppleStoreAccessTokenProvider {

    private final String keyId;
    private final String issuerId;
    private final String bundleId;
    private final PrivateKey privateKey;
    private final AtomicReference<CachedToken> cached = new AtomicReference<>();

    public AppleStoreAccessTokenProvider(
            IapGuardProperties properties,
            @Value("${APPLE_IAP_KEY_ID:}") String keyId,
            @Value("${APPLE_IAP_ISSUER_ID:}") String issuerId,
            @Value("${APPLE_IAP_PRIVATE_KEY:}") String privateKeyPem) {
        this.keyId = keyId;
        this.issuerId = issuerId;
        this.bundleId = properties.getAppleBundleId();
        if (privateKeyPem == null || privateKeyPem.isBlank()) {
            this.privateKey = null;
            return;
        }
        try {
            String normalized = privateKeyPem
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] decoded = Base64.getDecoder().decode(normalized.getBytes(StandardCharsets.UTF_8));
            this.privateKey = KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("APPLE_IAP_PRIVATE_KEY_INVALID", ex);
        }
    }

    public String bearerToken() {
        if (privateKey == null || keyId == null || issuerId == null) {
            throw new IllegalStateException("APPLE_IAP_NOT_CONFIGURED");
        }
        CachedToken current = cached.get();
        if (current != null && current.validUntil.isAfter(Instant.now().plusSeconds(30))) {
            return current.token;
        }
        Instant now = Instant.now();
        String jwt = Jwts.builder()
                .header().add("kid", keyId).add("typ", "JWT").and()
                .issuer(issuerId)
                .issuedAt(java.util.Date.from(now))
                .expiration(java.util.Date.from(now.plusSeconds(1200)))
                .audience().add("appstoreconnect-v1").and()
                .claim("bid", bundleId)
                .signWith(privateKey)
                .compact();
        cached.set(new CachedToken(jwt, Instant.now().plusSeconds(1100)));
        return jwt;
    }

    private record CachedToken(String token, Instant validUntil) {}
}