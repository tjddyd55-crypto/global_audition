package com.audition.platform.application.notifications;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

/** Apple Push Notification service 용 ES256 JWT. 키 원문은 로그에 남기지 않는다. */
public final class ApnsJwtFactory {
    private ApnsJwtFactory() {}

    public static String create(ApnsCredentials credentials, Instant now) {
        try {
            ECPrivateKey key = readPkcs8(credentials.privateKeyPem());
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.ES256).keyID(credentials.keyId().trim()).build(),
                    new JWTClaimsSet.Builder()
                            .issuer(credentials.teamId().trim())
                            .issueTime(Date.from(now))
                            .build());
            jwt.sign(new ECDSASigner(key));
            return jwt.serialize();
        } catch (JOSEException | RuntimeException ex) {
            throw new IllegalStateException("APNS_JWT_SIGN_FAILED", ex);
        }
    }

    static ECPrivateKey readPkcs8(String pem) {
        if (pem == null || pem.isBlank()) {
            throw new IllegalArgumentException("APNS_PRIVATE_KEY_MISSING");
        }
        String body = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        try {
            byte[] der = Base64.getDecoder().decode(body);
            return (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception ex) {
            throw new IllegalArgumentException("APNS_PRIVATE_KEY_INVALID", ex);
        }
    }
}
