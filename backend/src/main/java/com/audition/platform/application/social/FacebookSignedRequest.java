package com.audition.platform.application.social;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Meta {@code signed_request} 를 앱 시크릿으로 검증한다.
 * 서명은 인코딩된 payload 문자열에 대한 HMAC-SHA256 이며, 비교는 상수 시간이다.
 */
@Component
public class FacebookSignedRequest {
    private static final String ALGORITHM = "HMAC-SHA256";

    private final SocialLoginProperties properties;
    private final ObjectMapper objectMapper;

    public FacebookSignedRequest(SocialLoginProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public String requireUserId(String signedRequest) {
        if (!properties.facebookEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SOCIAL_LOGIN_NOT_CONFIGURED");
        }
        JsonNode payload = parse(signedRequest);
        String userId = text(payload, "user_id");
        if (userId == null) {
            throw invalid();
        }
        return userId;
    }

    JsonNode parse(String signedRequest) {
        if (signedRequest == null || signedRequest.isBlank()) {
            throw invalid();
        }
        String[] parts = signedRequest.split("\\.", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw invalid();
        }
        byte[] provided = decode(parts[0]);
        byte[] expected = FacebookCrypto.hmacSha256(parts[1].getBytes(StandardCharsets.US_ASCII), properties.facebookAppSecret());
        if (!FacebookCrypto.constantTimeEquals(provided, expected)) {
            throw invalid();
        }
        JsonNode payload = readJson(decode(parts[1]));
        String algorithm = text(payload, "algorithm");
        if (algorithm == null || !ALGORITHM.equalsIgnoreCase(algorithm)) {
            throw invalid();
        }
        return payload;
    }

    private JsonNode readJson(byte[] raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (Exception ex) {
            throw invalid();
        }
    }

    private static byte[] decode(String value) {
        try {
            return Base64.getUrlDecoder().decode(pad(value));
        } catch (IllegalArgumentException ex) {
            throw invalid();
        }
    }

    private static String pad(String value) {
        int remainder = value.length() % 4;
        if (remainder == 0) {
            return value;
        }
        return value + "====".substring(remainder);
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text;
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "FACEBOOK_SIGNED_REQUEST_INVALID");
    }
}
