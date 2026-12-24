package com.audition.platform.domain.credit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_transactions")
public class CreditTransaction {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    /** 양수: 충전, 음수: 차감 */
    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 32)
    private String type;

    @Column(nullable = false, length = 128)
    private String reason;

    @Column(name = "reference_id", length = 256)
    private String referenceId;

    /** 운영자 지급·조정 시 관리자 user id */
    @Column(name = "granted_by")
    private UUID grantedBy;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "before_balance")
    private Long beforeBalance;

    @Column(name = "after_balance")
    private Long afterBalance;

    /** 지원 차감 시점의 전역 USD. 기존 행과 지원 이외 거래는 null. */
    @Column(name = "applied_fee_usd")
    private Long appliedFeeUsd;

    /** UsdCreditParity 로 계산한 차감 크레딧. applied_fee_usd 와 함께 기록한다. */
    @Column(name = "applied_credit_quantity")
    private Long appliedCreditQuantity;

    @Column(name = "ledger_environment", length = 8)
    private String ledgerEnvironment;

    @Column(name = "test_credit_amount", nullable = false)
    private long testCreditAmount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public long getAmount() {
        return amount;
    }

    public void setAmount(long amount) {
        this.amount = amount;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public UUID getGrantedBy() {
        return grantedBy;
    }

    public void setGrantedBy(UUID grantedBy) {
        this.grantedBy = grantedBy;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Long getBeforeBalance() {
        return beforeBalance;
    }

    public void setBeforeBalance(Long beforeBalance) {
        this.beforeBalance = beforeBalance;
    }

    public Long getAfterBalance() {
        return afterBalance;
    }

    public void setAfterBalance(Long afterBalance) {
        this.afterBalance = afterBalance;
    }

    public Long getAppliedFeeUsd() {
        return appliedFeeUsd;
    }

    public void setAppliedFeeUsd(Long appliedFeeUsd) {
        this.appliedFeeUsd = appliedFeeUsd;
    }

    public Long getAppliedCreditQuantity() {
        return appliedCreditQuantity;
    }

    public void setAppliedCreditQuantity(Long appliedCreditQuantity) {
        this.appliedCreditQuantity = appliedCreditQuantity;
    }

    public String getLedgerEnvironment() {
        return ledgerEnvironment;
    }

    public void setLedgerEnvironment(String ledgerEnvironment) {
        this.ledgerEnvironment = ledgerEnvironment;
    }

    public long getTestCreditAmount() {
        return testCreditAmount;
    }

    public void setTestCreditAmount(long testCreditAmount) {
        this.testCreditAmount = testCreditAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
