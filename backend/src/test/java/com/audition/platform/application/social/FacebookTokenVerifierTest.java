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

import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacebookTokenVerifierTest {

    private static RSAKey facebookKey;

    @BeforeAll
    static void keys() throws Exception {
        facebookKey = new RSAKeyGenerator(2048).keyID("fb1").generate();
    }

    @Test
    void acceptsValidAccessTokenForConfiguredApp() {
        FacebookTokenVerifier verifier = verifier(graph(
                new FacebookDebugToken(true, "fb-app", "fb-user-1", futureEpoch(), futureEpoch()),
                new FacebookProfile("fb-user-1", "Pat", "Pat@Example.com")));
        VerifiedSocialIdentity identity = verifier.verify("EAA-access-token", null);
        assertEquals(SocialProvider.FACEBOOK, identity.provider());
        assertEquals("fb-user-1", identity.subject());
        assertEquals("pat@example.com", identity.email());
        assertTrue(identity.emailVerified());
        assertEquals("Pat", identity.fullName());
    }

    @Test
    void rejectsInvalidWrongAppAndExpiredAccessTokens() {
        assertUnauthorized(verifier(graph(
                new FacebookDebugToken(false, "fb-app", "fb-user-1", futureEpoch(), futureEpoch()),
                new FacebookProfile("fb-user-1", "Pat", "pat@example.com"))), "EAA-invalid");
        assertUnauthorized(verifier(graph(
                new FacebookDebugToken(true, "other-app", "fb-user-1", futureEpoch(), futureEpoch()),
                new FacebookProfile("fb-user-1", "Pat", "pat@example.com"))), "EAA-wrong-app");
        assertUnauthorized(verifier(graph(
                new FacebookDebugToken(true, "fb-app", "fb-user-1", Instant.now().minusSeconds(120).getEpochSecond(), futureEpoch()),
                new FacebookProfile("fb-user-1", "Pat", "pat@example.com"))), "EAA-expired");
        assertUnauthorized(verifier(graph(
                new FacebookDebugToken(true, "fb-app", "fb-user-1", futureEpoch(), futureEpoch()),
                new FacebookProfile("other-user", "Pat", "pat@example.com"))), "EAA-mismatch");
    }

    @Test
    void missingEmailIsLeftUnverifiedForExistingSignupRules() {
        FacebookTokenVerifier verifier = verifier(graph(
                new FacebookDebugToken(true, "fb-app", "fb-user-2", 0L, null),
                new FacebookProfile("fb-user-2", "Phone User", null)));
        VerifiedSocialIdentity identity = verifier.verify("EAA-no-email", "Phone User");
        assertNull(identity.email());
        assertFalse(identity.emailVerified());
    }

    @Test
    void failsClosedWhenFacebookCredentialsUnset() {
        SocialLoginProperties properties = new SocialLoginProperties("g", "a", "", "", 900);
        FacebookTokenVerifier verifier = new FacebookTokenVerifier(properties, unusedGraph(), unusedJwks());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> verifier.verify("EAA-access-token", null));
        assertEquals(503, ex.getStatusCode().value());
    }

    @Test
    void acceptsLimitedLoginOidcToken() throws Exception {
        FacebookTokenVerifier verifier = verifier(unusedGraph());
        String token = sign(claims("https://www.facebook.com", "fb-app", "oidc-sub", "oidc@example.com").build());
        VerifiedSocialIdentity identity = verifier.verify(token, null);
        assertEquals("oidc-sub", identity.subject());
        assertEquals("oidc@example.com", identity.email());
        assertTrue(identity.emailVerified());
    }

    @Test
    void rejectsOidcTokenWithWrongAudience() throws Exception {
        FacebookTokenVerifier verifier = verifier(unusedGraph());
        String token = sign(claims("https://www.facebook.com", "other-app", "oidc-sub", "oidc@example.com").build());
        assertUnauthorized(verifier, token);
    }

    private static FacebookTokenVerifier verifier(FacebookGraphApi graph) {
        SocialLoginProperties properties = new SocialLoginProperties("g", "a", "fb-app", "fb-secret", 900);
        return new FacebookTokenVerifier(properties, graph, unusedJwks());
    }

    private static FacebookGraphApi graph(FacebookDebugToken debug, FacebookProfile profile) {
        return new FacebookGraphApi() {
            @Override
            public FacebookDebugToken debugToken(String inputToken) {
                return debug;
            }

            @Override
            public FacebookProfile fetchMe(String userAccessToken) {
                return profile;
            }
        };
    }

    private static FacebookGraphApi unusedGraph() {
        return graph(
                new FacebookDebugToken(true, "fb-app", "unused", futureEpoch(), futureEpoch()),
                new FacebookProfile("unused", "Unused", "unused@example.com"));
    }

    private static ImmutableJWKSet<SecurityContext> unusedJwks() {
        return new ImmutableJWKSet<>(new JWKSet(facebookKey.toPublicJWK()));
    }

    private static void assertUnauthorized(FacebookTokenVerifier verifier, String token) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> verifier.verify(token, null));
        assertEquals(401, ex.getStatusCode().value());
    }

    private static long futureEpoch() {
        return Instant.now().plusSeconds(3600).getEpochSecond();
    }

    private static JWTClaimsSet.Builder claims(String iss, String aud, String sub, String email) {
        long now = System.currentTimeMillis();
        return new JWTClaimsSet.Builder()
                .issuer(iss)
                .subject(sub)
                .audience(aud)
                .claim("email", email)
                .claim("name", "OIDC User")
                .issueTime(new Date(now))
                .expirationTime(new Date(now + 3_600_000L));
    }

    private static String sign(JWTClaimsSet claims) throws Exception {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(facebookKey.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(facebookKey));
        return jwt.serialize();
    }
}
