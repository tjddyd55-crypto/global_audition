package com.audition.platform.application.social;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocialIdTokenVerifierTest {

    private static RSAKey googleKey;
    private static RSAKey appleKey;

    @BeforeAll
    static void keys() throws Exception {
        googleKey = new RSAKeyGenerator(2048).keyID("g1").generate();
        appleKey = new RSAKeyGenerator(2048).keyID("a1").generate();
    }

    @Test
    void acceptsGoogleTokenForConfiguredAudience() throws Exception {
        SocialIdTokenVerifier verifier = verifier("google-web.apps.googleusercontent.com", "com.globalaudition.app");
        String token = sign(googleKey, claims("https://accounts.google.com", "google-web.apps.googleusercontent.com",
                "sub-1", "User@Example.com", true).build());
        VerifiedSocialIdentity identity = verifier.verify(SocialProvider.GOOGLE, token, null, null);
        assertEquals("sub-1", identity.subject());
        assertEquals("user@example.com", identity.email());
        assertTrue(identity.emailVerified());
    }

    @Test
    void acceptsAppleRelayEmailAndHashedNonce() throws Exception {
        SocialIdTokenVerifier verifier = verifier("google-web.apps.googleusercontent.com", "com.globalaudition.app");
        String nonce = "nonce-value";
        String token = sign(appleKey, claims("https://appleid.apple.com", "com.globalaudition.app",
                "apple-sub", "abcd@privaterelay.appleid.com", true)
                .claim("nonce", SocialIdTokenVerifier.sha256Hex(nonce))
                .build());
        VerifiedSocialIdentity identity = verifier.verify(SocialProvider.APPLE, token, nonce, "Hong Gil");
        assertTrue(identity.privateRelay());
        assertEquals("Hong Gil", identity.fullName());
    }

    @Test
    void failsClosedWhenClientIdsMissingOrAudienceWrong() throws Exception {
        SocialIdTokenVerifier unconfigured = verifier("", "");
        String token = sign(googleKey, claims("https://accounts.google.com", "google-web.apps.googleusercontent.com",
                "sub-1", "user@example.com", true).build());
        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> unconfigured.verify(SocialProvider.GOOGLE, token, null, null));
        assertEquals(503, missing.getStatusCode().value());

        SocialIdTokenVerifier verifier = verifier("other-client", "com.globalaudition.app");
        ResponseStatusException badAud = assertThrows(ResponseStatusException.class,
                () -> verifier.verify(SocialProvider.GOOGLE, token, null, null));
        assertEquals(401, badAud.getStatusCode().value());
    }

    private static SocialIdTokenVerifier verifier(String googleIds, String appleIds) {
        SocialLoginProperties properties = new SocialLoginProperties(googleIds, appleIds, 900);
        return new SocialIdTokenVerifier(
                properties,
                new ImmutableJWKSet<SecurityContext>(new JWKSet(googleKey.toPublicJWK())),
                new ImmutableJWKSet<SecurityContext>(new JWKSet(appleKey.toPublicJWK())));
    }

    private static JWTClaimsSet.Builder claims(String iss, String aud, String sub, String email, boolean verified) {
        long now = System.currentTimeMillis();
        return new JWTClaimsSet.Builder()
                .issuer(iss)
                .subject(sub)
                .audience(aud)
                .claim("email", email)
                .claim("email_verified", verified)
                .issueTime(new Date(now))
                .expirationTime(new Date(now + 3_600_000L));
    }

    private static String sign(RSAKey key, JWTClaimsSet claims) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}
