package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentCatalogStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final GooglePubSubPushAuth pushAuth;
    private final GooglePlayPurchaseVerifier googleVerifier;
    private final IapTestPurchaseVerifier testVerifier;

    public IapGoogleRtdnService(
            ObjectMapper objectMapper,
            IapRefundService refunds,
            PaymentCatalogStore catalog,
            IapGuardProperties properties,
            GooglePubSubPushAuth pushAuth,
            GooglePlayPurchaseVerifier googleVerifier,
            IapTestPurchaseVerifier testVerifier) {
        this.objectMapper = objectMapper;
        this.refunds = refunds;
        this.catalog = catalog;
        this.properties = properties;
        this.pushAuth = pushAuth;
        this.googleVerifier = googleVerifier;
        this.testVerifier = testVerifier;
    }

    public Map<String, Object> receivePubSubPush(String rawBody, String authorization) {
        if (!pushAuth.verifyAuthorization(authorization)) {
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
                    String sku = oneTime.path("sku").asText(null);
                    if (!confirmPlayRefund(token, sku, type)) {
                        return Map.of("status", "PLAY_API_REFUND_UNCONFIRMED", "messageId", messageId);
                    }
                    return refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                            IapChannel.GOOGLE_PLAY,
                            messageId,
                            "ONE_TIME_PRODUCT_CANCELED",
                            token,
                            null,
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
                String sku = voided.path("sku").asText(null);
                if (!confirmPlayRefund(token, sku, -1)) {
                    return Map.of("status", "PLAY_API_REFUND_UNCONFIRMED", "messageId", messageId);
                }
                return refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                        IapChannel.GOOGLE_PLAY,
                        messageId,
                        "VOIDED_PURCHASE",
                        token,
                        voided.path("orderId").asText(null),
                        null,
                        null,
                        null,
                        null,
                        Instant.ofEpochMilli(eventTime),
                        data));
            }
            catalog.insertWebhook(
                    UUID.randomUUID(),
                    IapChannel.GOOGLE_PLAY.name(),
                    "UNKNOWN",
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

    private boolean confirmPlayRefund(String purchaseToken, String sku, int notificationType) {
        if (purchaseToken == null || purchaseToken.isBlank()) {
            return false;
        }
        if (purchaseToken.startsWith(IapTestPurchaseVerifier.TOKEN_PREFIX) && testVerifier.active()) {
            return true;
        }
        if (sku == null || sku.isBlank() || !googleVerifier.configured()) {
            return false;
        }
        GooglePlayPurchaseVerifier.PlayPurchaseSnapshot snap = googleVerifier.fetchPurchaseSnapshot(sku, purchaseToken);
        if (!snap.ok()) {
            return false;
        }
        return snap.refundedOrCanceled() || notificationType == 2;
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