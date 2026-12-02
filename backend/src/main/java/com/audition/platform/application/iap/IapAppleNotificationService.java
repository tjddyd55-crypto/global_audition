package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentCatalogStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
public class IapAppleNotificationService {

    private final ObjectMapper objectMapper;
    private final IapRefundService refunds;
    private final PaymentCatalogStore catalog;
    private final IapAppleJwsVerifier jwsVerifier;
    private final IapAppleJwsPayloadDecoder jwsDecoder;

    public IapAppleNotificationService(
            ObjectMapper objectMapper,
            IapRefundService refunds,
            PaymentCatalogStore catalog,
            IapAppleJwsVerifier jwsVerifier,
            IapAppleJwsPayloadDecoder jwsDecoder) {
        this.objectMapper = objectMapper;
        this.refunds = refunds;
        this.catalog = catalog;
        this.jwsVerifier = jwsVerifier;
        this.jwsDecoder = jwsDecoder;
    }

    public Map<String, Object> receive(String rawBody) {
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            String signedPayload = root.path("signedPayload").asText();
            if (signedPayload == null || signedPayload.isBlank()) {
                return Map.of("status", "PAYLOAD_MISSING");
            }
            if (!jwsVerifier.verify(signedPayload)) {
                catalog.insertError(null, IapChannel.APPLE_IAP.name(), "APPLE_JWS_INVALID", "SN V2 signature invalid");
                return Map.of("status", "SIGNATURE_INVALID");
            }
            JsonNode payload = jwsDecoder.decodePayload(signedPayload);
            String notificationType = payload.path("notificationType").asText();
            String notificationUuid = payload.path("notificationUUID").asText(UUID.randomUUID().toString());
            String signedTx = payload.path("data").path("signedTransactionInfo").asText(null);
            JsonNode tx = payload;
            if (signedTx != null && !signedTx.isBlank()) {
                if (!jwsVerifier.verify(signedTx)) {
                    return Map.of("status", "SIGNATURE_INVALID", "scope", "signedTransactionInfo");
                }
                tx = jwsDecoder.decodePayload(signedTx);
            }
            String transactionId = tx.path("transactionId").asText();
            String originalTransactionId = tx.path("originalTransactionId").asText(null);
            String productId = tx.path("productId").asText();
            String webhookEnvironment = resolveAppleEnvironment(tx);
            if (isRefundType(notificationType)) {
                return refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                        IapChannel.APPLE_IAP,
                        notificationUuid,
                        notificationType,
                        null,
                        transactionId,
                        originalTransactionId,
                        null,
                        null,
                        null,
                        Instant.now(),
                        payload));
            }
            catalog.insertWebhook(
                    UUID.randomUUID(),
                    IapChannel.APPLE_IAP.name(),
                    webhookEnvironment,
                    notificationUuid,
                    null,
                    true,
                    false,
                    sha256(rawBody),
                    "IGNORED");
            return Map.of("status", "IGNORED", "type", notificationType, "productId", productId);
        } catch (Exception ex) {
            catalog.insertError(null, IapChannel.APPLE_IAP.name(), "APPLE_SN_PARSE_FAILED", ex.getMessage());
            return Map.of("status", "PARSE_FAILED");
        }
    }

    private static boolean isRefundType(String type) {
        return type != null && (type.contains("REFUND") || type.contains("REVOKE"));
    }

    private static String resolveAppleEnvironment(JsonNode tx) {
        String raw = tx.path("environment").asText("");
        if ("Production".equalsIgnoreCase(raw)) {
            return "LIVE";
        }
        return "TEST";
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