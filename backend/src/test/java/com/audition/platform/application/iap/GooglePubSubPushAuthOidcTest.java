package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.nimbusds.jose.JOSEObjectType;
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
import org.springframework.mock.env.MockEnvironment;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pub/Sub push OIDC verification with a locally generated key set. Token shape mirrors a real Google ID token
 * (iss accounts.google.com, single-string aud, azp/email/email_verified) minted with target_audience.
 */
class GooglePubSubPushAuthOidcTest {

    private static final String AUD = "https://backend-production-b968.up.railway.app/api/payments/webhooks/GOOGLE_PLAY";
    private static final String SA = "play-billing-verifier@global-audition-prod.iam.gserviceaccount.com";
    private static final String ISS = "https://accounts.google.com";

    private static RSAKey signingKey;
    private static RSAKey otherKey;

    @BeforeAll
    static void keys() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID("kid-1").generate();
        otherKey = new RSAKeyGenerator(2048).keyID("kid-1").generate();
    }

    private static GooglePubSubPushAuth auth(String audience, String email) {
        IapGuardProperties props = new IapGuardProperties();
        PaymentEnvironmentGuard guard = new PaymentEnvironmentGuard(
                new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production"));
        return new GooglePubSubPushAuth(props, guard, audience, email,
                new ImmutableJWKSet<SecurityContext>(new JWKSet(signingKey.toPublicJWK())));
    }

    private static JWTClaimsSet.Builder claims() {
        long now = System.currentTimeMillis();
        return new JWTClaimsSet.Builder()
                .issuer(ISS)
                .subject("1234567890")
                .audience(AUD)
                .claim("azp", SA)
                .claim("email", SA)
                .claim("email_verified", true)
                .issueTime(new Date(now))
                .expirationTime(new Date(now + 3_600_000L));
    }

    private static String sign(JWTClaimsSet claims, RSAKey key, JWSAlgorithm alg) throws Exception {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(alg).keyID(key.getKeyID()).type(JOSEObjectType.JWT).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static String valid() throws Exception {
        return sign(claims().build(), signingKey, JWSAlgorithm.RS256);
    }

    @Test
    void acceptsGoogleShapedTokenWithSingleStringAudience() throws Exception {
        // Regression: aud is parsed as a List; the old String.valueOf(aud) compared "[url]" to "url".
        assertTrue(auth(AUD, SA).verifyAuthorization("Bearer " + valid()));
    }

    @Test
    void acceptsLowercaseBearerScheme() throws Exception {
        assertTrue(auth(AUD, SA).verifyAuthorization("bearer " + valid()));
    }

    @Test
    void acceptsWithoutEmailPinWhenNotConfigured() throws Exception {
        assertTrue(auth(AUD, "").verifyAuthorization("Bearer " + valid()));
    }

    @Test
    void acceptsAudienceListContainingExpected() throws Exception {
        String jwt = sign(claims().audience(List.of("https://other", AUD)).build(), signingKey, JWSAlgorithm.RS256);
        assertTrue(auth(AUD, SA).verifyAuthorization("Bearer " + jwt));
    }

    @Test
    void acceptsAlternateGoogleIssuerForm() throws Exception {
        String jwt = sign(claims().issuer("accounts.google.com").build(), signingKey, JWSAlgorithm.RS256);
        assertTrue(auth(AUD, SA).verifyAuthorization("Bearer " + jwt));
    }

    @Test
    void rejectsAudienceMismatchIncludingTrailingSlash() throws Exception {
        assertFalse(auth(AUD + "/", SA).verifyAuthorization("Bearer " + valid()));
        assertFalse(auth("https://other.example/hook", SA).verifyAuthorization("Bearer " + valid()));
    }

    @Test
    void rejectsWrongIssuer() throws Exception {
        String jwt = sign(claims().issuer("https://evil.example").build(), signingKey, JWSAlgorithm.RS256);
        assertFalse(auth(AUD, SA).verifyAuthorization("Bearer " + jwt));
    }

    @Test
    void rejectsWrongOrUnverifiedEmailWhenPinned() throws Exception {
        String other = sign(claims().claim("email", "someone@example.com").build(), signingKey, JWSAlgorithm.RS256);
        assertFalse(auth(AUD, SA).verifyAuthorization("Bearer " + other));
        String unverified = sign(claims().claim("email_verified", false).build(), signingKey, JWSAlgorithm.RS256);
        assertFalse(auth(AUD, SA).verifyAuthorization("Bearer " + unverified));
        String missing = sign(
                new JWTClaimsSet.Builder().issuer(ISS).audience(AUD)
                        .expirationTime(new Date(System.currentTimeMillis() + 60_000)).build(),
                signingKey, JWSAlgorithm.RS256);
        assertFalse(auth(AUD, SA).verifyAuthorization("Bearer " + missing));
    }

    @Test
    void rejectsExpiredBeyondSkewAndToleratesSmallSkew() throws Exception {
        long now = System.currentTimeMillis();
        String expired = sign(claims().expirationTime(new Date(now - 300_000)).build(), signingKey, JWSAlgorithm.RS256);
        assertFalse(auth(AUD, SA).verifyAuthorization("Bearer " + expired));
        String justExpired = sign(claims().expirationTime(new Date(now - 10_000)).build(), signingKey, JWSAlgorithm.RS256);
        assertTrue(auth(AUD, SA).verifyAuthorization("Bearer " + justExpired));
    }

    @Test
    void rejectsTokenSignedByDifferentKeyWithSameKid() throws Exception {
        String forged = sign(claims().build(), otherKey, JWSAlgorithm.RS256);
        assertFalse(auth(AUD, SA).verifyAuthorization("Bearer " + forged));
    }

    @Test
    void rejectsNonRs256Algorithm() throws Exception {
        String rs512 = sign(claims().build(), signingKey, JWSAlgorithm.RS512);
        assertFalse(auth(AUD, SA).verifyAuthorization("Bearer " + rs512));
    }

    @Test
    void rejectsGarbageMissingAndBlankAudienceConfig() throws Exception {
        GooglePubSubPushAuth a = auth(AUD, SA);
        assertFalse(a.verifyAuthorization(null));
        assertFalse(a.verifyAuthorization("Bearer "));
        assertFalse(a.verifyAuthorization("Bearer not-a-jwt"));
        assertFalse(a.verifyAuthorization("Basic " + valid()));
        // production without an audience is fail-closed: auth required and nothing can satisfy it
        assertFalse(auth("", SA).verifyAuthorization("Bearer " + valid()));
    }
}
