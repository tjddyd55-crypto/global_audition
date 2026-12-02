package com.audition.platform.application.payment.gateway;

import com.audition.platform.application.payment.MoneyMinor;
import com.audition.platform.application.payment.PayPalApiProperties;
import com.audition.platform.application.payment.PayPalStartupGuard;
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
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * PayPal Orders v2 (sandbox/live). 자격 증명이 없으면 주문을 만들지 않고 성공으로 처리하지 않는다.
 */
@Component
public class PayPalAdapter implements PaymentGateway {

    public static final String CODE = "PAYPAL";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final PayPalApiProperties apiProperties;
    private final PayPalStartupGuard startupGuard;
    private final String envWebhookId;

    public PayPalAdapter(
            ObjectMapper objectMapper,
            PayPalApiProperties apiProperties,
            PayPalStartupGuard startupGuard,
            @Value("${app.payment.paypal.webhook-id:}") String envWebhookId) {
        this.objectMapper = objectMapper;
        this.apiProperties = apiProperties;
        this.startupGuard = startupGuard;
        this.envWebhookId = envWebhookId == null ? "" : envWebhookId.trim();
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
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
                ProviderCapability.IDEMPOTENCY);
    }

    @Override
    public GatewaySession createSession(PaymentOrder order, GatewayContext context) {
        requireCredentials(context);
        startupGuard.assertPayPalExecutionAllowed();
        boolean live = "LIVE".equalsIgnoreCase(trim(context.environment()));
        String apiBase = apiProperties.resolveApiBase(live);
        try {
            String token = accessToken(apiBase, context);
            String requestId = paypalRequestId("create", order.getOrderNo());
            ObjectNode body = objectMapper.createObjectNode();
            body.put("intent", "CAPTURE");
            ObjectNode purchaseUnit = objectMapper.createObjectNode();
            purchaseUnit.put("custom_id", order.getOrderNo());
            ObjectNode amount = objectMapper.createObjectNode();
            amount.put("currency_code", order.getChargeCurrency() == null ? "USD" : order.getChargeCurrency());
            amount.put("value", minorToDecimal(order.getChargeAmountMinor(), order.getChargeCurrency()));
            purchaseUnit.set("amount", amount);
            body.set("purchase_units", objectMapper.createArrayNode().add(purchaseUnit));
            HttpResponse<String> response = sendJson(
                    apiBase,
                    token,
                    "POST",
                    "/v2/checkout/orders",
                    objectMapper.writeValueAsString(body),
                    requestId);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new PaymentGatewayException("PAYPAL_ORDER_CREATE_FAILED");
            }
            JsonNode json = objectMapper.readTree(response.body());
            String approve = findApproveLink(json);
            if (approve == null || approve.isBlank()) {
                throw new PaymentGatewayException("PAYPAL_APPROVE_LINK_MISSING");
            }
            return new GatewaySession(approve, context.clientId());
        } catch (PaymentGatewayException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PaymentGatewayException("PAYPAL_INTERRUPTED");
        } catch (Exception ex) {
            throw new PaymentGatewayException("PAYPAL_NETWORK");
        }
    }

    @Override
    public GatewayConfirm confirm(PaymentOrder order, GatewayCommand command, GatewayContext context) {
        requireCredentials(context);
        startupGuard.assertPayPalExecutionAllowed();
        if (command.paymentKey() == null || command.paymentKey().isBlank()) {
            throw new PaymentGatewayException("PAYPAL_ORDER_ID_MISSING");
        }
        boolean live = "LIVE".equalsIgnoreCase(trim(context.environment()));
        String apiBase = apiProperties.resolveApiBase(live);
        String requestId = paypalRequestId("capture", order.getOrderNo());
        try {
            String token = accessToken(apiBase, context);
            HttpResponse<String> response = sendJson(
                    apiBase,
                    token,
                    "POST",
                    "/v2/checkout/orders/" + command.paymentKey().trim() + "/capture",
                    "{}",
                    requestId);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                GatewayConfirm synced = syncCaptureStatus(apiBase, token, command.paymentKey().trim(), order);
                if (synced != null) {
                    return synced;
                }
                return new GatewayConfirm(Outcome.FAILED, command.paymentKey(), "PAYPAL_CAPTURE_FAILED");
            }
            return parseCaptureConfirm(objectMapper.readTree(response.body()), command.paymentKey());
        } catch (PaymentGatewayException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new GatewayConfirm(Outcome.RETRYABLE, command.paymentKey(), "PAYPAL_INTERRUPTED");
        } catch (Exception ex) {
            return new GatewayConfirm(Outcome.RETRYABLE, command.paymentKey(), "PAYPAL_NETWORK");
        }
    }

    @Override
    public GatewayRefund refund(PaymentOrder order, GatewayCommand command, GatewayContext context) {
        requireCredentials(context);
        startupGuard.assertPayPalExecutionAllowed();
        String captureId = order.getPaypalCaptureId();
        if (captureId == null || captureId.isBlank()) {
            throw new PaymentGatewayException("PAYPAL_REFUND_REQUIRES_CAPTURE_ID");
        }
        long charge = order.getChargeAmountMinor() == null ? 0L : order.getChargeAmountMinor();
        long remaining = Math.max(0L, charge - order.getRefundedMinor());
        long refundMinor = command.refundMinor();
        if (refundMinor < 1 || refundMinor > remaining) {
            throw new PaymentGatewayException("REFUND_AMOUNT_INVALID");
        }
        boolean live = "LIVE".equalsIgnoreCase(trim(context.environment()));
        String apiBase = apiProperties.resolveApiBase(live);
        String requestId = command.idempotencyKey() != null && !command.idempotencyKey().isBlank()
                ? command.idempotencyKey().trim()
                : paypalRequestId("refund", order.getOrderNo() + "-" + refundMinor);
        try {
            String token = accessToken(apiBase, context);
            ObjectNode body = objectMapper.createObjectNode();
            ObjectNode amount = objectMapper.createObjectNode();
            amount.put("currency_code", order.getChargeCurrency() == null ? "USD" : order.getChargeCurrency());
            amount.put("value", minorToDecimal(refundMinor, order.getChargeCurrency()));
            body.set("amount", amount);
            HttpResponse<String> response = sendJson(
                    apiBase,
                    token,
                    "POST",
                    "/v2/payments/captures/" + captureId.trim() + "/refund",
                    objectMapper.writeValueAsString(body),
                    requestId);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new PaymentGatewayException("PAYPAL_REFUND_FAILED");
            }
            JsonNode json = objectMapper.readTree(response.body());
            String refundId = json.path("id").asText(captureId);
            return new GatewayRefund(true, refundId);
        } catch (PaymentGatewayException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PaymentGatewayException("PAYPAL_INTERRUPTED");
        } catch (Exception ex) {
            throw new PaymentGatewayException("PAYPAL_NETWORK");
        }
    }

    @Override
    public GatewayWebhook verifyWebhook(String rawBody, WebhookDelivery delivery, GatewayContext context) {
        String webhookId = resolveWebhookId(context);
        if (webhookId == null || webhookId.isBlank() || delivery == null) {
            return new GatewayWebhook(false, null, null, null);
        }
        if (delivery.paypalTransmissionId() == null || delivery.paypalTransmissionTime() == null || delivery.paypalCertUrl() == null
                || delivery.paypalAuthAlgo() == null || delivery.paypalTransmissionSig() == null) {
            return new GatewayWebhook(false, null, null, null);
        }
        boolean live = "LIVE".equalsIgnoreCase(trim(context.environment()));
        String apiBase = apiProperties.resolveApiBase(live);
        try {
            requireCredentials(context);
            startupGuard.assertPayPalExecutionAllowed();
            String token = accessToken(apiBase, context);
            ObjectNode body = objectMapper.createObjectNode();
            body.put("auth_algo", delivery.paypalAuthAlgo());
            body.put("cert_url", delivery.paypalCertUrl());
            body.put("transmission_id", delivery.paypalTransmissionId());
            body.put("transmission_sig", delivery.paypalTransmissionSig());
            body.put("transmission_time", delivery.paypalTransmissionTime());
            body.put("webhook_id", webhookId);
            body.put("webhook_event", objectMapper.readTree(rawBody == null ? "{}" : rawBody));
            HttpResponse<String> response = sendJson(
                    apiBase,
                    token,
                    "POST",
                    "/v1/notifications/verify-webhook-signature",
                    objectMapper.writeValueAsString(body),
                    null);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return new GatewayWebhook(false, null, null, null);
            }
            JsonNode json = objectMapper.readTree(response.body());
            if (!"SUCCESS".equalsIgnoreCase(json.path("verification_status").asText(""))) {
                return new GatewayWebhook(false, null, null, null);
            }
            JsonNode event = objectMapper.readTree(rawBody == null ? "{}" : rawBody);
            String eventId = event.path("id").asText(null);
            String orderNo = null;
            JsonNode resource = event.path("resource");
            if (resource.has("custom_id")) {
                orderNo = resource.path("custom_id").asText(null);
            } else if (resource.has("purchase_units") && resource.get("purchase_units").isArray() && resource.get("purchase_units").size() > 0) {
                orderNo = resource.get("purchase_units").get(0).path("custom_id").asText(null);
            }
            Outcome outcome = mapPayPalEvent(event.path("event_type").asText(""));
            return new GatewayWebhook(true, eventId, orderNo, outcome);
        } catch (Exception ex) {
            return new GatewayWebhook(false, null, null, null);
        }
    }

    public static GatewayConfirm parseCaptureConfirm(JsonNode json, String fallbackOrderId) {
        String status = json.path("status").asText("");
        if (!"COMPLETED".equalsIgnoreCase(status)) {
            return new GatewayConfirm(Outcome.FAILED, fallbackOrderId, "PAYPAL_STATUS_" + status);
        }
        JsonNode captures = json.path("purchase_units");
        if (captures.isArray() && !captures.isEmpty()) {
            JsonNode payments = captures.get(0).path("payments").path("captures");
            if (payments.isArray() && !payments.isEmpty()) {
                String captureId = payments.get(0).path("id").asText("");
                if (!captureId.isBlank()) {
                    return new GatewayConfirm(Outcome.PAID, captureId, null);
                }
            }
        }
        return new GatewayConfirm(Outcome.PAID, fallbackOrderId, null);
    }

    private GatewayConfirm syncCaptureStatus(String apiBase, String token, String orderId, PaymentOrder order) throws Exception {
        HttpResponse<String> response = sendJson(apiBase, token, "GET", "/v2/checkout/orders/" + orderId, null, null);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            return null;
        }
        JsonNode json = objectMapper.readTree(response.body());
        GatewayConfirm parsed = parseCaptureConfirm(json, orderId);
        if (parsed.outcome() == Outcome.PAID) {
            return parsed;
        }
        return null;
    }

    private static Outcome mapPayPalEvent(String eventType) {
        if (eventType == null) {
            return Outcome.PENDING;
        }
        return switch (eventType.toUpperCase(Locale.ROOT)) {
            case "PAYMENT.CAPTURE.COMPLETED" -> Outcome.PAID;
            case "PAYMENT.CAPTURE.DENIED", "PAYMENT.CAPTURE.DECLINED" -> Outcome.FAILED;
            case "PAYMENT.CAPTURE.REFUNDED", "PAYMENT.CAPTURE.REVERSED" -> Outcome.CANCELLED;
            default -> Outcome.PENDING;
        };
    }

    private String resolveWebhookId(GatewayContext context) {
        if (context.merchantId() != null && !context.merchantId().isBlank()) {
            return context.merchantId().trim();
        }
        return envWebhookId.isBlank() ? null : envWebhookId;
    }

    static String paypalRequestId(String action, String orderNo) {
        return "paypal-" + action + "-" + (orderNo == null ? "" : orderNo.trim());
    }

    private static String findApproveLink(JsonNode json) {
        JsonNode links = json.path("links");
        if (!links.isArray()) {
            return null;
        }
        for (JsonNode link : links) {
            if ("approve".equalsIgnoreCase(link.path("rel").asText(""))) {
                return link.path("href").asText(null);
            }
        }
        return null;
    }

    private static void requireCredentials(GatewayContext context) {
        if (context.clientId() == null || context.clientId().isBlank()
                || context.secret() == null || context.secret().isBlank()) {
            throw new PaymentGatewayException("PAYPAL_NOT_CONFIGURED");
        }
    }

    private String accessToken(String apiBase, GatewayContext context) throws Exception {
        String basic = Base64.getEncoder().encodeToString(
                (context.clientId() + ":" + context.secret()).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiBase + "/v1/oauth2/token"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + basic)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("grant_type=client_credentials"))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new PaymentGatewayException("PAYPAL_AUTH_FAILED");
        }
        JsonNode json = objectMapper.readTree(response.body());
        String token = json.path("access_token").asText("");
        if (token.isBlank()) {
            throw new PaymentGatewayException("PAYPAL_AUTH_FAILED");
        }
        return token;
    }

    private HttpResponse<String> sendJson(
            String apiBase, String token, String method, String path, String body, String paypalRequestId)
            throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(apiBase + path))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json");
        if (paypalRequestId != null && !paypalRequestId.isBlank()) {
            builder.header("PayPal-Request-Id", paypalRequestId.trim());
        }
        if ("GET".equalsIgnoreCase(method)) {
            builder.GET();
        } else {
            builder.method(method, HttpRequest.BodyPublishers.ofString(body == null ? "{}" : body));
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    public static String minorToDecimal(Long minor, String currency) {
        if (minor == null) {
            return "0.00";
        }
        String code = currency == null || currency.isBlank() ? "USD" : currency.trim();
        int scale = MoneyMinor.scale(code);
        return BigDecimal.valueOf(minor, scale).setScale(scale, RoundingMode.HALF_UP).toPlainString();
    }

    private static String trim(String value) {
        return value == null ? "" : value.strip();
    }
}