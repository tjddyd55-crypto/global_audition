package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentCatalogStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
public class IapGoogleRtdnService {

    private final ObjectMapper objectMapper;
    private final IapRefundService refunds;
    private final PaymentCatalogStore catalog;
    private final IapGuardProperties properties;
    private final String pubsubAudience;

    public IapGoogleRtdnService(
            ObjectMapper objectMapper,
            IapRefundService refunds,
            PaymentCatalogStore catalog,
            IapGuardProperties properties,
            @Value("${GOOGLE_PUBSUB_AUDIENCE:}") String pubsubAudience) {
        this.objectMapper = objectMapper;
        this.refunds = refunds;
        this.catalog = catalog;
        this.properties = properties;
        this.pubsubAudience = pubsubAudience;
    }

    public Map<String, Object> receivePubSubPush(String rawBody, String authorization) {
        if (!authorizationValid(authorization)) {
            catalog.insertError(null, IapChannel.GOOGLE_PLAY.name(), "RTDN_AUTH_INVALID", "Pub/Sub auth failed");
            return Map.of("status", "AUTH_INVALID");
        }
        try {
            JsonNode envelope = objectMapper.readTree(rawBody);
            String messageId = envelope.path("message").path("messageId").asText(UUID.randomUUID().toString());
            String dataB64 = envelope.path("message").path("data").asText();
            byte[] decoded = Base64.getDecoder().decode(dataB64);
            JsonNode data = objectMapper.readTree(decoded);
            String packageName = data.path("packageName").asText();
            if (!properties.getAndroidPackageName().equals(packageName)) {
                return Map.of("status", "PACKAGE_MISMATCH");
            }
            long eventTime = data.path("eventTimeMillis").asLong(Instant.now().toEpochMilli());
            JsonNode oneTime = data.path("oneTimeProductNotification");
            if (!oneTime.isMissingNode()) {
                int type = oneTime.path("notificationType").asInt();
                if (type == 2) {
                    String token = oneTime.path("purchaseToken").asText();
                    return refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                            IapChannel.GOOGLE_PLAY,
                            messageId,
                            "ONE_TIME_PRODUCT_CANCELED",
                            token,
                            null,
                            null,
                            null,
                            null,
                            Instant.ofEpochMilli(eventTime),
                            data));
                }
            }
            JsonNode voided = data.path("voidedPurchaseNotification");
            if (!voided.isMissingNode()) {
                String token = voided.path("purchaseToken").asText();
                return refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                        IapChannel.GOOGLE_PLAY,
                        messageId,
                        "VOIDED_PURCHASE",
                        token,
                        voided.path("orderId").asText(null),
                        null,
                        null,
                        null,
                        Instant.ofEpochMilli(eventTime),
                        data));
            }
            catalog.insertWebhook(
                    UUID.randomUUID(),
                    IapChannel.GOOGLE_PLAY.name(),
                    "TEST",
                    messageId,
                    null,
                    true,
                    false,
                    sha256(rawBody),
                    "IGNORED");
            return Map.of("status", "IGNORED", "messageId", messageId);
        } catch (Exception ex) {
            catalog.insertError(null, IapChannel.GOOGLE_PLAY.name(), "RTDN_PARSE_FAILED", ex.getMessage());
            return Map.of("status", "PARSE_FAILED");
        }
    }

    private boolean authorizationValid(String authorization) {
        if (pubsubAudience == null || pubsubAudience.isBlank()) {
            return true;
        }
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return false;
        }
        String token = authorization.substring("Bearer ".length()).trim();
        return !token.isBlank();
    }

    private static String sha256(String body) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return null;
        }
    }
}