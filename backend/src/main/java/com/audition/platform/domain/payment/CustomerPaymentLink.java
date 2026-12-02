package com.audition.platform.domain.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_payment_links")
public class CustomerPaymentLink {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
  @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    @Column(name = "target_user_id", nullable = false)
    private UUID targetUserId;

    @Column(name = "issued_by_admin_id", nullable = false)
    private UUID issuedByAdminId;

    @Column(name = "package_id")
    private UUID packageId;

    @Column(name = "allow_user_package_choice", nullable = false)
    private boolean allowUserPackageChoice;

    @Column(name = "issue_reason", nullable = false, columnDefinition = "TEXT")
    private String issueReason;

    @Column(name = "support_ticket_ref", length = 128)
    private String supportTicketRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "link_status", nullable = false, length = 24)
    private CustomerPaymentLinkStatus linkStatus;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "max_successful_payments", nullable = false)
    private int maxSuccessfulPayments = 1;

    @Column(name = "successful_payment_count", nullable = false)
    private int successfulPaymentCount;

    @Column(name = "active_order_no", length = 64)
    private String activeOrderNo;

    @Column(name = "security_code_hash", nullable = false, length = 64)
    private String securityCodeHash;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by")
    private UUID revokedBy;

    @Column(name = "superseded_by_id")
    private UUID supersededById;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public UUID getTargetUserId() {
        return targetUserId;
    }

    public void setTargetUserId(UUID targetUserId) {
        this.targetUserId = targetUserId;
    }

    public UUID getIssuedByAdminId() {
        return issuedByAdminId;
    }

    public void setIssuedByAdminId(UUID issuedByAdminId) {
        this.issuedByAdminId = issuedByAdminId;
    }

    public UUID getPackageId() {
        return packageId;
    }

    public void setPackageId(UUID packageId) {
        this.packageId = packageId;
    }

    public boolean isAllowUserPackageChoice() {
        return allowUserPackageChoice;
    }

    public void setAllowUserPackageChoice(boolean allowUserPackageChoice) {
        this.allowUserPackageChoice = allowUserPackageChoice;
    }

    public String getIssueReason() {
        return issueReason;
    }

    public void setIssueReason(String issueReason) {
        this.issueReason = issueReason;
    }

    public String getSupportTicketRef() {
        return supportTicketRef;
    }

    public void setSupportTicketRef(String supportTicketRef) {
        this.supportTicketRef = supportTicketRef;
    }

    public CustomerPaymentLinkStatus getLinkStatus() {
        return linkStatus;
    }

    public void setLinkStatus(CustomerPaymentLinkStatus linkStatus) {
        this.linkStatus = linkStatus;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public int getMaxSuccessfulPayments() {
        return maxSuccessfulPayments;
    }

    public void setMaxSuccessfulPayments(int maxSuccessfulPayments) {
        this.maxSuccessfulPayments = maxSuccessfulPayments;
    }

    public int getSuccessfulPaymentCount() {
        return successfulPaymentCount;
    }

    public void setSuccessfulPaymentCount(int successfulPaymentCount) {
        this.successfulPaymentCount = successfulPaymentCount;
    }

    public String getActiveOrderNo() {
        return activeOrderNo;
    }

    public void setActiveOrderNo(String activeOrderNo) {
        this.activeOrderNo = activeOrderNo;
    }

    public String getSecurityCodeHash() {
        return securityCodeHash;
    }

    public void setSecurityCodeHash(String securityCodeHash) {
        this.securityCodeHash = securityCodeHash;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public UUID getRevokedBy() {
        return revokedBy;
    }

    public void setRevokedBy(UUID revokedBy) {
        this.revokedBy = revokedBy;
    }

    public UUID getSupersededById() {
        return supersededById;
    }

    public void setSupersededById(UUID supersededById) {
        this.supersededById = supersededById;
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
}