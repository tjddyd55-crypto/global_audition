package com.audition.platform.api.dto.me;

import java.time.Instant;

/** 지원자 마이페이지·지원 내역에 노출하는 오디션 취소·반환 요약. */
public class ApplicationRefundViewFields {

    private String auditionStatus;
    private String auditionCancelReason;
    private String refundStatus;
    private Instant refundCompletedAt;
    private long refundPaidCredits;
    private long refundFreeCredits;
    private long refundPoints;

    public String getAuditionStatus() {
        return auditionStatus;
    }

    public void setAuditionStatus(String auditionStatus) {
        this.auditionStatus = auditionStatus;
    }

    public String getAuditionCancelReason() {
        return auditionCancelReason;
    }

    public void setAuditionCancelReason(String auditionCancelReason) {
        this.auditionCancelReason = auditionCancelReason;
    }

    public String getRefundStatus() {
        return refundStatus;
    }

    public void setRefundStatus(String refundStatus) {
        this.refundStatus = refundStatus;
    }

    public Instant getRefundCompletedAt() {
        return refundCompletedAt;
    }

    public void setRefundCompletedAt(Instant refundCompletedAt) {
        this.refundCompletedAt = refundCompletedAt;
    }

    public long getRefundPaidCredits() {
        return refundPaidCredits;
    }

    public void setRefundPaidCredits(long refundPaidCredits) {
        this.refundPaidCredits = refundPaidCredits;
    }

    public long getRefundFreeCredits() {
        return refundFreeCredits;
    }

    public void setRefundFreeCredits(long refundFreeCredits) {
        this.refundFreeCredits = refundFreeCredits;
    }

    public long getRefundPoints() {
        return refundPoints;
    }

    public void setRefundPoints(long refundPoints) {
        this.refundPoints = refundPoints;
    }
}