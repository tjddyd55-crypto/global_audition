package com.audition.platform.application.payment.gateway;

import com.audition.platform.application.payment.TossPaymentsClient;
import com.audition.platform.application.payment.TossPaymentsException;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayCommand;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayConfirm;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayContext;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayRefund;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewaySession;
import com.audition.platform.application.payment.gateway.GatewayTypes.GatewayWebhook;
import com.audition.platform.application.payment.gateway.GatewayTypes.Outcome;
import com.audition.platform.application.payment.gateway.GatewayTypes.WebhookDelivery;
import com.audition.platform.domain.payment.PaymentOrder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * 국내 토스와 해외 토스는 설정이 다르고 어댑터는 하나다.
 * 시크릿이 없으면 API를 호출하지 않는다.
 */
@Component
public class TossPaymentsAdapter implements PaymentGateway {

    public static final String CODE = "TOSS";
    private static final long WEBHOOK_MAX_SKEW_SECONDS = 300;

    private final TossPaymentsClient client;
    private final ObjectMapper objectMapper;

    public TossPaymentsAdapter(TossPaymentsClient client, ObjectMapper objectMapper) {
        this.client = client;
        this.objectMapper = objectMapper;
    }

    @Override
    public String adapterCode() {
        return CODE;
    }

    @Override
    public boolean implemented() {
        return true;
    }

    @Override
    public Set<ProviderCapability> capabilities() {
        return EnumSet.of(
                ProviderCapability.ORDER_CREATE,
                ProviderCapability.SESSION,
                ProviderCapability.CONFIRM,
                ProviderCapability.STATUS,
                ProviderCapability.SUCCESS,
                ProviderCapability.FAIL,
                ProviderCapability.USER_CANCEL,
                ProviderCapability.FULL_REFUND,
                ProviderCapability.PARTIAL_REFUND,
                ProviderCapability.WEBHOOK,
                ProviderCapability.RETRY,
                ProviderCapability.IDEMPOTENCY);
    }

    @Override
    public GatewaySession createSession(PaymentOrder order, GatewayContext context) {
        if (context.clientKey() == null || context.clientKey().isBlank()) {
            throw new PaymentGatewayException("TOSS_CLIENT_KEY_MISSING");
        }
        return new GatewaySession("/credits/toss-checkout?orderNo=" + order.getOrderNo(), context.clientKey());
    }

    @Override
    public GatewayConfirm confirm(PaymentOrder order, GatewayCommand command, GatewayContext context) {
        requireSecret(context);
        if (command.paymentKey() == null || command.paymentKey().isBlank()) {
            throw new PaymentGatewayException("TOSS_PAYMENT_KEY_MISSING");
        }
        if (order.getChargeAmountMinor() == null) {
            throw new PaymentGatewayException("CHARGE_AMOUNT_MISSING");
        }
        String idem = TossPaymentsClient.idempotencyConfirm(order.getOrderNo());
        try {
            JsonNode payload = client.confirm(
                    context.secret(),
                    command.paymentKey().trim(),
                    order.getOrderNo(),
                    order.getChargeAmountMinor(),
                    idem);
            return confirmFromPaymentJson(payload, command.paymentKey(), order.getOrderNo(), order.getChargeAmountMinor(), order.getChargeCurrency());
        } catch (TossPaymentsException ex) {
            try {
                JsonNode payload = client.getPayment(context.secret(), command.paymentKey().trim());
                GatewayConfirm synced = confirmFromPaymentJson(
                        payload,
                        command.paymentKey(),
                        order.getOrderNo(),
                        order.getChargeAmountMinor(),
                        order.getChargeCurrency());
                if (synced.outcome() == Outcome.PAID) {
                    return synced;
                }
            } catch (RuntimeException ignored) {
                // keep original failure
            }
            return new GatewayConfirm(Outcome.FAILED, command.paymentKey(), ex.getTossCode());
        }
    }

    @Override
    public GatewayRefund refund(PaymentOrder order, GatewayCommand command, GatewayContext context) {
        requireSecret(context);
        if (order.getPaymentKey() == null || order.getPaymentKey().isBlank()) {
            throw new PaymentGatewayException("TOSS_PAYMENT_KEY_MISSING");
        }
        long charge = order.getChargeAmountMinor() == null ? 0L : order.getChargeAmountMinor();
        long remaining = Math.max(0L, charge - order.getRefundedMinor());
        long refundMinor = command.refundMinor();
        if (refundMinor < 1 || refundMinor > remaining) {
            throw new PaymentGatewayException("REFUND_AMOUNT_INVALID");
        }
        boolean partial = refundMinor < remaining;
        if (partial && !capabilities().contains(ProviderCapability.PARTIAL_REFUND)) {
            throw new PaymentGatewayException("PARTIAL_REFUND_NOT_SUPPORTED");
        }
        String idem = command.idempotencyKey() != null && !command.idempotencyKey().isBlank()
                ? command.idempotencyKey().trim()
                : TossPaymentsClient.idempotencyCancel(order.getPaymentKey(), "refund", refundMinor);
        try {
            Long cancelAmount = partial ? refundMinor : null;
            client.cancel(context.secret(), order.getPaymentKey(), "refund", cancelAmount, idem);
            return new GatewayRefund(true, order.getPaymentKey());
        } catch (TossPaymentsException ex) {
            throw new PaymentGatewayException(ex.getTossCode());
        }
    }

    @Override
    public GatewayWebhook verifyWebhook(String rawBody, WebhookDelivery delivery, GatewayContext context) {
        if (context.webhookSecret() == null || context.webhookSecret().isBlank() || delivery == null) {
            return new GatewayWebhook(false, null, null, null);
        }
        String body = rawBody == null ? "" : rawBody;
        if (!verifyTossSignature(body, delivery, context.webhookSecret())) {
            return new GatewayWebhook(false, null, null, null);
        }
        JsonNode root = parse(body);
        if (root == null) {
            return new GatewayWebhook(false, null, null, null);
        }
        JsonNode data = root.has("data") && root.get("data").isObject() ? root.get("data") : root;
        String eventId = text(root, "eventId");
        if (eventId == null) {
            eventId = delivery.tossTransmissionId();
        }
        String orderNo = text(data, "orderId");
        String status = text(data, "status");
        Outcome outcome = mapStatus(status);
        return new GatewayWebhook(true, eventId, orderNo, outcome);
    }

    /**
     * 토스 v2 웹훅 서명: HMAC-SHA256("{payload}:{transmissionTime}") → Base64, compare to each v1: segment.
     */
    static boolean verifyTossSignature(String rawBody, WebhookDelivery delivery, String secret) {
        String header = delivery.tossSignatureHeader();
        String transmissionTime = delivery.tossTransmissionTime();
        if (header == null || header.isBlank() || transmissionTime == null || transmissionTime.isBlank() || secret == null) {
            String legacy = delivery.legacySignature();
            if (legacy == null || legacy.isBlank()) {
                return false;
            }
            return legacy.equals(hmacBase64(rawBody == null ? "" : rawBody, secret));
        }
        if (!transmissionWithinSkew(transmissionTime)) {
            return false;
        }
        String signedPayload = (rawBody == null ? "" : rawBody) + ":" + transmissionTime.trim();
        String expected = hmacBase64(signedPayload, secret);
        return Arrays.stream(header.split(","))
                .map(String::trim)
                .filter(part -> part.regionMatches(true, 0, "v1:", 0, 3))
                .map(part -> part.substring(3).trim())
                .anyMatch(expected::equals);
    }

    public GatewayConfirm confirmFromPaymentJson(
            JsonNode payload, String paymentKey, String orderNo, long expectedMinor, String expectedCurrency) {
        if (payload == null) {
            return new GatewayConfirm(Outcome.FAILED, paymentKey, "TOSS_EMPTY_RESPONSE");
        }
        String responseOrder = text(payload, "orderId");
        if (responseOrder != null && !responseOrder.equals(orderNo)) {
            return new GatewayConfirm(Outcome.FAILED, paymentKey, "TOSS_ORDER_MISMATCH");
        }
        String status = text(payload, "status");
        if (!"DONE".equalsIgnoreCase(status)) {
            return new GatewayConfirm(Outcome.FAILED, paymentKey, "TOSS_STATUS_" + (status == null ? "" : status));
        }
        long paid = payload.has("totalAmount") ? payload.get("totalAmount").asLong() : -1;
        if (paid != expectedMinor) {
            return new GatewayConfirm(Outcome.FAILED, paymentKey, "TOSS_AMOUNT_MISMATCH");
        }
        if (expectedCurrency != null && !expectedCurrency.isBlank()) {
            String currency = text(payload, "currency");
            if (currency != null && !currency.equalsIgnoreCase(expectedCurrency.trim())) {
                return new GatewayConfirm(Outcome.FAILED, paymentKey, "TOSS_CURRENCY_MISMATCH");
            }
        }
        String key = text(payload, "paymentKey");
        if (key == null) {
            key = paymentKey;
        }
        return new GatewayConfirm(Outcome.PAID, key, null);
    }

    private static Outcome mapStatus(String status) {
        if (status == null) {
            return Outcome.PENDING;
        }
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "DONE" -> Outcome.PAID;
            case "CANCELED", "CANCELLED", "PARTIAL_CANCELED" -> Outcome.CANCELLED;
            case "ABORTED", "EXPIRED" -> Outcome.FAILED;
            default -> Outcome.PENDING;
        };
    }

    private JsonNode parse(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            return null;
        }
    }

    private static String text(JsonNode node, String field) {
        return node != null && node.hasNonNull(field) ? node.get(field).asText() : null;
    }

    private static void requireSecret(GatewayContext context) {
        if (context.secret() == null || context.secret().isBlank()) {
            throw new PaymentGatewayException("TOSS_SECRET_MISSING");
        }
    }

    private static String hmacBase64(String body, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new PaymentGatewayException("TOSS_WEBHOOK_SIGN_FAILED");
        }
    }

    static boolean transmissionWithinSkew(String transmissionTime) {
        try {
            Instant sent = Instant.parse(transmissionTime.trim());
            long skew = Math.abs(Instant.now().getEpochSecond() - sent.getEpochSecond());
            return skew <= WEBHOOK_MAX_SKEW_SECONDS;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}