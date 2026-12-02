package com.audition.platform.application.payment.gateway;

public final class GatewayTypes {

    private GatewayTypes() {
    }

    public enum Outcome {
        PAID,
        FAILED,
        CANCELLED,
        PENDING,
        RETRYABLE
    }

    public record GatewayContext(
            String providerId,
            String environment,
            String clientKey,
            String clientId,
            String secret,
            String webhookSecret,
            String merchantId) {

        public GatewayContext(
                String providerId,
                String environment,
                String clientKey,
                String clientId,
                String secret,
                String webhookSecret) {
            this(providerId, environment, clientKey, clientId, secret, webhookSecret, null);
        }
    }

    public record GatewayCommand(
            String scenario,
            Long chargeAmountMinor,
            String paymentKey,
            String idempotencyKey,
            long refundMinor) {
    }

    public record GatewaySession(String redirectPath, String clientKey) {
    }

    public record GatewayConfirm(Outcome outcome, String providerTxId, String reason) {
    }

    public record GatewayRefund(boolean accepted, String providerRefundId) {
    }

    public record GatewayWebhook(boolean signatureValid, String eventId, String orderNo, Outcome outcome) {
    }

    /** Inbound webhook metadata. Toss v2 uses dedicated headers; legacy integrations use {@link #legacySignature}. */
    public record WebhookDelivery(
            String legacySignature,
            String tossSignatureHeader,
            String tossTransmissionTime,
            String tossTransmissionId,
            String paypalTransmissionId,
            String paypalTransmissionTime,
            String paypalTransmissionSig,
            String paypalCertUrl,
            String paypalAuthAlgo) {

        public WebhookDelivery(
                String legacySignature,
                String tossSignatureHeader,
                String tossTransmissionTime,
                String tossTransmissionId) {
            this(legacySignature, tossSignatureHeader, tossTransmissionTime, tossTransmissionId, null, null, null, null, null);
        }

        public static WebhookDelivery legacy(String signature) {
            return new WebhookDelivery(signature, null, null, null);
        }

        public static WebhookDelivery paypal(
                String transmissionId,
                String transmissionTime,
                String transmissionSig,
                String certUrl,
                String authAlgo) {
            return new WebhookDelivery(null, null, null, null, transmissionId, transmissionTime, transmissionSig, certUrl, authAlgo);
        }
    }
}
