package com.audition.platform.application.social;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Facebook app secret 기반 HMAC. 서명 비교는 상수 시간으로 한다. */
final class FacebookCrypto {
    private FacebookCrypto() {
    }

    static String hmacSha256Hex(String payload, String secret) {
        return HexFormat.of().formatHex(hmacSha256(payload.getBytes(StandardCharsets.UTF_8), secret));
    }

    static byte[] hmacSha256(byte[] payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("FACEBOOK_HMAC_FAILED", ex);
        }
    }

    static boolean constantTimeEquals(byte[] left, byte[] right) {
        if (left == null || right == null) {
            return false;
        }
        return MessageDigest.isEqual(left, right);
    }
}
