package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "RAILWAY_ENVIRONMENT_NAME=development",
        "GOOGLE_PUBSUB_AUDIENCE=https://rtdn.test/audience",
        "app.iap.test-verifier-enabled=true",
        "app.iap.test-signing-secret=it-iap-signing-secret",
})
class IapGoogleRtdnAuthIT {

    @Autowired private IapGoogleRtdnService rtdn;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void rejectsRtdnWithoutBearerWhenAudienceConfigured() throws Exception {
        String inner = objectMapper.writeValueAsString(Map.of(
                "packageName", "com.globalaudition.app",
                "eventTimeMillis", String.valueOf(System.currentTimeMillis())));
        String envelope = objectMapper.writeValueAsString(Map.of(
                "message", Map.of(
                        "messageId", "auth-1",
                        "data", Base64.getEncoder().encodeToString(inner.getBytes(StandardCharsets.UTF_8)))));
        Map<String, Object> res = rtdn.receivePubSubPush(envelope, null);
        assertEquals("AUTH_INVALID", res.get("status"));
    }

    @Test
    void acceptsTestRtdnBearerWhenAudienceConfigured() throws Exception {
        String auth = GooglePubSubPushAuth.mintTestRtdnAuth(
                "https://rtdn.test/audience", "it-iap-signing-secret");
        String inner = objectMapper.writeValueAsString(Map.of(
                "packageName", "com.globalaudition.app",
                "eventTimeMillis", String.valueOf(System.currentTimeMillis())));
        String envelope = objectMapper.writeValueAsString(Map.of(
                "message", Map.of(
                        "messageId", "auth-2",
                        "data", Base64.getEncoder().encodeToString(inner.getBytes(StandardCharsets.UTF_8)))));
        Map<String, Object> res = rtdn.receivePubSubPush(envelope, "Bearer " + auth);
        assertEquals("IGNORED", res.get("status"));
    }
}