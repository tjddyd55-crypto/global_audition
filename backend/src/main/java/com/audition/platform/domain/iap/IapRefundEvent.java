package com.audition.platform.domain.iap;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "iap_refund_events")
public class IapRefundEvent {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
  private UUID id;

    @Column(nullable = false, length = 16)
    private String channel;

    @Column(name = "external_event_id", nullable = false, length = 256)
    private String externalEventId;

    @Column(name = "idempotency_key", nullable = false, length = 256)
    private String idempotencyKey;

    @Column(name = "receipt_id")
    private UUID receiptId;

    @Column(name = "payment_order_id")
    private UUID paymentOrderId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "store_purchase_token", length = 512)
    private String storePurchaseToken;

    @Column(name = "store_transaction_id", length = 256)
    private String storeTransactionId;

    @Column(name = "original_transaction_id", length = 256)
    private String originalTransactionId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "credits_requested", nullable = false)
    private long creditsRequested;

    @Column(name = "credits_revoked", nullable = false)
    private long creditsRevoked;

    @Column(name = "credits_unrecoverable", nullable = false)
    private long creditsUnrecoverable;

    @Column(name = "refund_amount_minor")
    private Long refundAmountMinor;

    @Column(name = "charge_currency", length = 3)
    private String chargeCurrency;

    @Column(name = "store_fee_minor")
    private Long storeFeeMinor;

    @Column(name = "tax_minor")
    private Long taxMinor;

    @Column(name = "settlement_phase", nullable = false, length = 16)
    private String settlementPhase = "EXPECTED";

    @Column(name = "settlement_note", columnDefinition = "TEXT")
    private String settlementNote;

    @Column(name = "attribution_recorded", nullable = false)
    private boolean attributionRecorded;

    @Column(nullable = false)
    private boolean processed = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload", columnDefinition = "jsonb")
    private JsonNode rawPayload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getExternalEventId() {
        return externalEventId;
    }

    public void setExternalEventId(String externalEventId) {
        this.externalEventId = externalEventId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public UUID getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(UUID receiptId) {
        this.receiptId = receiptId;
    }

    public UUID getPaymentOrderId() {
        return paymentOrderId;
    }

    public void setPaymentOrderId(UUID paymentOrderId) {
        this.paymentOrderId = paymentOrderId;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getStorePurchaseToken() {
        return storePurchaseToken;
    }

    public void setStorePurchaseToken(String storePurchaseToken) {
        this.storePurchaseToken = storePurchaseToken;
    }

    public String getStoreTransactionId() {
        return storeTransactionId;
    }

    public void setStoreTransactionId(String storeTransactionId) {
        this.storeTransactionId = storeTransactionId;
    }

    public String getOriginalTransactionId() {
        return originalTransactionId;
    }

    public void setOriginalTransactionId(String originalTransactionId) {
        this.originalTransactionId = originalTransactionId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public long getCreditsRequested() {
        return creditsRequested;
    }

    public void setCreditsRequested(long creditsRequested) {
        this.creditsRequested = creditsRequested;
    }

    public long getCreditsRevoked() {
        return creditsRevoked;
    }

    public void setCreditsRevoked(long creditsRevoked) {
        this.creditsRevoked = creditsRevoked;
    }

    public long getCreditsUnrecoverable() {
        return creditsUnrecoverable;
    }

    public void setCreditsUnrecoverable(long creditsUnrecoverable) {
        this.creditsUnrecoverable = creditsUnrecoverable;
    }

    public Long getRefundAmountMinor() {
        return refundAmountMinor;
    }

    public void setRefundAmountMinor(Long refundAmountMinor) {
        this.refundAmountMinor = refundAmountMinor;
    }

    public String getChargeCurrency() {
        return chargeCurrency;
    }

    public void setChargeCurrency(String chargeCurrency) {
        this.chargeCurrency = chargeCurrency;
    }

    public Long getStoreFeeMinor() {
        return storeFeeMinor;
    }

    public void setStoreFeeMinor(Long storeFeeMinor) {
        this.storeFeeMinor = storeFeeMinor;
    }

    public Long getTaxMinor() {
        return taxMinor;
    }

    public void setTaxMinor(Long taxMinor) {
        this.taxMinor = taxMinor;
    }

    public String getSettlementPhase() {
        return settlementPhase;
    }

    public void setSettlementPhase(String settlementPhase) {
        this.settlementPhase = settlementPhase;
    }

    public String getSettlementNote() {
        return settlementNote;
    }

    public void setSettlementNote(String settlementNote) {
        this.settlementNote = settlementNote;
    }

    public boolean isAttributionRecorded() {
        return attributionRecorded;
    }

    public void setAttributionRecorded(boolean attributionRecorded) {
        this.attributionRecorded = attributionRecorded;
    }

    public boolean isProcessed() {
        return processed;
    }

    public void setProcessed(boolean processed) {
        this.processed = processed;
    }

    public JsonNode getRawPayload() {
        return rawPayload;
    }

    public void setRawPayload(JsonNode rawPayload) {
        this.rawPayload = rawPayload;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}