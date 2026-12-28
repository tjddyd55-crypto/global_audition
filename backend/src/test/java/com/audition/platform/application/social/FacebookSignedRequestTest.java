package com.audition.platform.application.social;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FacebookSignedRequestTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void acceptsValidSignatureAndRejectsTampering() {
        FacebookSignedRequest parser = parser("fb-secret");
        String signed = sign("fb-secret", "{\"algorithm\":\"HMAC-SHA256\",\"user_id\":\"218471\"}");
        assertEquals("218471", parser.requireUserId(signed));

        String[] parts = signed.split("\\.", 2);
        String tampered = parts[0] + "." + parts[1] + "x";
        ResponseStatusException invalid = assertThrows(ResponseStatusException.class, () -> parser.requireUserId(tampered));
        assertEquals(401, invalid.getStatusCode().value());
    }

    @Test
    void rejectsWrongSecretAndDisabledConfig() {
        FacebookSignedRequest parser = parser("fb-secret");
        String signed = sign("other-secret", "{\"algorithm\":\"HMAC-SHA256\",\"user_id\":\"218471\"}");
        assertEquals(401, assertThrows(ResponseStatusException.class, () -> parser.requireUserId(signed))
                .getStatusCode().value());

        FacebookSignedRequest disabled = new FacebookSignedRequest(
                new SocialLoginProperties("g", "a", "", "", 900), mapper);
        assertEquals(503, assertThrows(ResponseStatusException.class, () -> disabled.requireUserId("a.b"))
                .getStatusCode().value());
    }

    private FacebookSignedRequest parser(String secret) {
        return new FacebookSignedRequest(new SocialLoginProperties("g", "a", "fb-app", secret, 900), mapper);
    }

    static String sign(String secret, String json) {
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.getBytes(StandardCharsets.UTF_8));
        String sig = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(FacebookCrypto.hmacSha256(payload.getBytes(StandardCharsets.US_ASCII), secret));
        return sig + "." + payload;
    }
}
