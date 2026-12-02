package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Decodes JWS payload JSON; TEST-JWS uses HMAC test prefix, production uses standard Base64URL segments. */
@Component
public class IapAppleJwsPayloadDecoder {

    private final ObjectMapper objectMapper;

    public IapAppleJwsPayloadDecoder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JsonNode decodePayload(String jws) {
        if (jws == null || jws.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try {
            if (jws.startsWith(IapAppleJwsVerifier.TEST_JWS_PREFIX)) {
                String body = jws.substring(IapAppleJwsVerifier.TEST_JWS_PREFIX.length());
                int dot = body.lastIndexOf('.');
                if (dot < 0) {
                    return objectMapper.createObjectNode();
                }
                return objectMapper.readTree(body.substring(0, dot));
            }
            String[] parts = jws.split("\\.");
            if (parts.length < 2) {
                return objectMapper.createObjectNode();
            }
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            return objectMapper.readTree(payload);
        } catch (Exception ex) {
            return objectMapper.createObjectNode();
        }
    }

    /** Raw JSON string of the payload for callers that need string form. */
    public String decodePayloadJson(String jws) {
        try {
            return objectMapper.writeValueAsString(decodePayload(jws));
        } catch (Exception ex) {
            return "{}";
        }
    }

    public static byte[] signingInputBytes(String jws) {
        int lastDot = jws.lastIndexOf('.');
        if (lastDot <= 0) {
            return new byte[0];
        }
        return jws.substring(0, lastDot).getBytes(StandardCharsets.US_ASCII);
    }
}