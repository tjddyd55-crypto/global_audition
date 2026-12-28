package com.audition.platform.application.notifications;

import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApnsJwtFactoryTest {

    @Test
    void signsEs256JwtWithTeamIssuerAndKeyId() throws Exception {
        String pem = pkcs8Pem();
        ApnsCredentials credentials = new ApnsCredentials("KEY123", "TEAM123456", "com.globalaudition.app", pem, false);
        String jwt = ApnsJwtFactory.create(credentials, Instant.parse("2026-01-01T00:00:00Z"));
        SignedJWT parsed = SignedJWT.parse(jwt);
        assertEquals("KEY123", parsed.getHeader().getKeyID());
        assertEquals("ES256", parsed.getHeader().getAlgorithm().getName());
        assertEquals("TEAM123456", parsed.getJWTClaimsSet().getIssuer());
        assertTrue(credentials.host().contains("sandbox"));
    }

    @Test
    void rejectsMissingKey() {
        assertThrows(IllegalArgumentException.class, () -> ApnsJwtFactory.readPkcs8(""));
        ApnsCredentials incomplete = new ApnsCredentials("", "TEAM", "com.globalaudition.app", "x", true);
        assertTrue(!incomplete.complete());
        assertTrue(new ApnsCredentials("k", "t", "b", "p", true).host().contains("api.push.apple.com"));
    }

    private static String pkcs8Pem() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair = generator.generateKeyPair();
        ECPrivateKey privateKey = (ECPrivateKey) pair.getPrivate();
        String body = Base64.getEncoder().encodeToString(privateKey.getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----";
    }
}
