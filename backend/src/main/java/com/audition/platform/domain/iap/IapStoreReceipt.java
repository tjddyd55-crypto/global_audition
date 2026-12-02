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
@Table(name = "iap_store_receipts")
public class IapStoreReceipt {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 16)
    private String channel;

    @Column(name = "store_transaction_id", nullable = false, length = 256)
    private String storeTransactionId;

    @Column(name = "purchase_token", length = 512)
    private String purchaseToken;

    @Column(name = "payment_order_id")
    private UUID paymentOrderId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "credit_package_id", nullable = false)
    private UUID creditPackageId;

    @Column(name = "store_product_id", nullable = false, length = 120)
    private String storeProductId;

    @Column(nullable = false, length = 8)
    private String environment;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus;

    @Column(name = "consume_status", nullable = false, length = 32)
    private String consumeStatus = "PENDING";

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "consume_ack_at")
    private Instant consumeAckAt;

    @Column(name = "fail_reason", columnDefinition = "TEXT")
    private String failReason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload", columnDefinition = "jsonb")
    private JsonNode rawPayload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "reprocess_attempts", nullable = false)
    private int reprocessAttempts;

    @Column(name = "last_reprocess_at")
    private Instant lastReprocessAt;

    @Column(name = "server_consume_status", nullable = false, length = 32)
    private String serverConsumeStatus = "NOT_APPLICABLE";

    @Column(name = "server_consume_at")
    private Instant serverConsumeAt;

    @Column(name = "server_consume_attempts", nullable = false)
    private int serverConsumeAttempts;

    @Column(name = "server_consume_last_error", columnDefinition = "TEXT")
    private String serverConsumeLastError;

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

    public String getStoreTransactionId() {
        return storeTransactionId;
    }

    public void setStoreTransactionId(String storeTransactionId) {
        this.storeTransactionId = storeTransactionId;
    }

    public String getPurchaseToken() {
        return purchaseToken;
    }

    public void setPurchaseToken(String purchaseToken) {
        this.purchaseToken = purchaseToken;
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

    public UUID getCreditPackageId() {
        return creditPackageId;
    }

    public void setCreditPackageId(UUID creditPackageId) {
        this.creditPackageId = creditPackageId;
    }

    public String getStoreProductId() {
        return storeProductId;
    }

    public void setStoreProductId(String storeProductId) {
        this.storeProductId = storeProductId;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public String getConsumeStatus() {
        return consumeStatus;
    }

    public void setConsumeStatus(String consumeStatus) {
        this.consumeStatus = consumeStatus;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(Instant verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public Instant getConsumeAckAt() {
        return consumeAckAt;
    }

    public void setConsumeAckAt(Instant consumeAckAt) {
        this.consumeAckAt = consumeAckAt;
    }

    public String getFailReason() {
        return failReason;
    }

    public void setFailReason(String failReason) {
        this.failReason = failReason;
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public int getReprocessAttempts() {
        return reprocessAttempts;
    }

    public void setReprocessAttempts(int reprocessAttempts) {
        this.reprocessAttempts = reprocessAttempts;
    }

    public Instant getLastReprocessAt() {
        return lastReprocessAt;
    }

    public void setLastReprocessAt(Instant lastReprocessAt) {
        this.lastReprocessAt = lastReprocessAt;
    }

    public String getServerConsumeStatus() {
        return serverConsumeStatus;
    }

    public void setServerConsumeStatus(String serverConsumeStatus) {
        this.serverConsumeStatus = serverConsumeStatus;
    }

    public Instant getServerConsumeAt() {
        return serverConsumeAt;
    }

    public void setServerConsumeAt(Instant serverConsumeAt) {
        this.serverConsumeAt = serverConsumeAt;
    }

    public int getServerConsumeAttempts() {
        return serverConsumeAttempts;
    }

    public void setServerConsumeAttempts(int serverConsumeAttempts) {
        this.serverConsumeAttempts = serverConsumeAttempts;
    }

    public String getServerConsumeLastError() {
        return serverConsumeLastError;
    }

    public void setServerConsumeLastError(String serverConsumeLastError) {
        this.serverConsumeLastError = serverConsumeLastError;
    }
}