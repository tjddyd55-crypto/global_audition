package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Signed test tokens for automated integration tests only. Never active in production.
 */
@Component
public class IapTestPurchaseVerifier implements StorePurchaseVerifier {

    public static final String TOKEN_PREFIX = "TEST-IAP:";

    private final IapGuardProperties properties;
    private final IapEnvironmentGuard environmentGuard;
    private final PaymentEnvironmentGuard paymentEnvironmentGuard;
    private final ObjectMapper objectMapper;

    public IapTestPurchaseVerifier(
            IapGuardProperties properties,
            IapEnvironmentGuard environmentGuard,
            PaymentEnvironmentGuard paymentEnvironmentGuard,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.environmentGuard = environmentGuard;
        this.paymentEnvironmentGuard = paymentEnvironmentGuard;
        this.objectMapper = objectMapper;
    }

    @Override
    public IapChannel channel() {
        return null;
    }

    public boolean active() {
        return permitsTestVerifier();
    }

    public boolean permitsTestVerifier() {
        if (paymentEnvironmentGuard.production()) {
            return false;
        }
        if (!properties.isTestVerifierEnabled()) {
            return false;
        }
        if (!environmentGuard.testCheckoutAllowed()) {
            return false;
        }
        if (environmentGuard.liveCheckoutAllowed()) {
            return false;
        }
        String secret = properties.getTestSigningSecret();
        return secret != null && !secret.isBlank();
    }

    public boolean permitsToken(String environment, String purchaseToken) {
        if (purchaseToken == null || !purchaseToken.startsWith(TOKEN_PREFIX)) {
            return false;
        }
        if ("LIVE".equalsIgnoreCase(environment)) {
            return false;
        }
        return permitsTestVerifier();
    }

    public StorePurchaseVerification tryVerify(IapChannel channel, VerifyStorePurchaseCommand command) {
        if (!active()) {
            return StorePurchaseVerification.rejected("TEST_VERIFIER_DISABLED");
        }
        String token = command.purchaseToken();
        if (!permitsToken(command.environment(), token)) {
            return StorePurchaseVerification.rejected("TEST_VERIFIER_DISABLED");
        }
        if (token == null || !token.startsWith(TOKEN_PREFIX)) {
            return StorePurchaseVerification.rejected("TEST_TOKEN_FORMAT");
        }
        String body = token.substring(TOKEN_PREFIX.length());
        int dot = body.lastIndexOf('.');
        if (dot < 0) {
            return StorePurchaseVerification.rejected("TEST_TOKEN_FORMAT");
        }
        String payload = body.substring(0, dot);
        String sig = body.substring(dot + 1);
        if (!constantTimeEquals(sig, sign(payload))) {
            return StorePurchaseVerification.rejected("TEST_TOKEN_SIGNATURE");
        }
        String[] parts = payload.split("\\|");
        if (parts.length < 4) {
            return StorePurchaseVerification.rejected("TEST_TOKEN_PAYLOAD");
        }
        String channelCode = parts[0];
        if (!channel.name().equals(channelCode)) {
            return StorePurchaseVerification.rejected("TEST_CHANNEL_MISMATCH");
        }
        String orderNo = parts[1];
        if (!orderNo.equals(command.orderNo())) {
            return StorePurchaseVerification.rejected("TEST_ORDER_MISMATCH");
        }
        String productId = parts[2];
        if (!productId.equals(command.storeProductId())) {
            return StorePurchaseVerification.rejected("TEST_PRODUCT_MISMATCH");
        }
        UUID userId;
        try {
            userId = UUID.fromString(parts[3]);
        } catch (IllegalArgumentException ex) {
            return StorePurchaseVerification.rejected("TEST_USER_MISMATCH");
        }
        if (!userId.equals(command.userId())) {
            return StorePurchaseVerification.rejected("TEST_USER_MISMATCH");
        }
        ObjectNode raw = objectMapper.createObjectNode();
        raw.put("mode", "TEST_VERIFIER");
        raw.put("channel", channelCode);
        raw.put("orderNo", orderNo);
        raw.put("productId", productId);
        String txId = "TEST-" + channelCode + "-" + sha256Short(token);
        return new StorePurchaseVerification(
                true, txId, token, userId, productId, "TEST", null, raw);
    }

    public String mintToken(IapChannel channel, String orderNo, String productId, UUID userId) {
        String payload = channel.name() + "|" + orderNo + "|" + productId + "|" + userId;
        return TOKEN_PREFIX + payload + "." + sign(payload);
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.getTestSigningSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("TEST_SIGNING_FAILED", ex);
        }
    }

    private static String sha256Short(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 24).toLowerCase(Locale.ROOT);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }

    @Override
    public StorePurchaseVerification verify(VerifyStorePurchaseCommand command) {
        throw new UnsupportedOperationException("Use tryVerify(channel, command)");
    }
}