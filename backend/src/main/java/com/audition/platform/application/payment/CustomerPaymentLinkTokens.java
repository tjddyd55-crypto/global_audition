package com.audition.platform.application.payment;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Component
public class CustomerPaymentLinkTokens {

    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final char[] SECURITY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    private final SecureRandom random = new SecureRandom();

    public String newUrlToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return URL_ENCODER.encodeToString(bytes);
    }

    public String newSecurityCode() {
        char[] code = new char[8];
        for (int i = 0; i < code.length; i++) {
            code[i] = SECURITY_ALPHABET[random.nextInt(SECURITY_ALPHABET.length)];
        }
        return new String(code);
    }

    public String hash(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("empty token");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(raw.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public String maskForLog(String raw) {
        if (raw == null || raw.length() < 8) {
            return "****";
        }
        return raw.substring(0, 4) + "…" + raw.substring(raw.length() - 4);
    }
}