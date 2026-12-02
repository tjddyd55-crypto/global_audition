package com.audition.platform.application.audition.cancel;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 오디션 취소 반환 설정. 유상 크레딧은 기본 무기한(달력 만료 없음); 자발 철회는 법무 검토 후 조정.
 */
@Component
@ConfigurationProperties(prefix = "app.application-refund")
public class ApplicationRefundProperties {

    /** 지원자 자발 철회 자동 반환 — 기본 비활성(정책 확정). */
    private boolean voluntaryRefundEnabled;

    /**
     * 유상 lot 복원 시 replay 순서를 뒤로 미루는 일수. 0=비활성(신규 구매 lot와 동일·즉시 사용).
     * 기존에 저장된 {@code application_credit_refund_restores.occurred_at}는 마이그레이션하지 않음.
     */
    private int paidLotExtensionDays;

    /**
     * 유상 크레딧 달력 만료 일수. 0=비활성(초기 운영 기본). 향후 도입 시 법무 고지·마이그레이션 별도.
     */
    private int paidCreditExpiryDays;

    public boolean isVoluntaryRefundEnabled() {
        return voluntaryRefundEnabled;
    }

    public void setVoluntaryRefundEnabled(boolean voluntaryRefundEnabled) {
        this.voluntaryRefundEnabled = voluntaryRefundEnabled;
    }

    public int getPaidLotExtensionDays() {
        return paidLotExtensionDays;
    }

    public void setPaidLotExtensionDays(int paidLotExtensionDays) {
        this.paidLotExtensionDays = paidLotExtensionDays;
    }

    public int getPaidCreditExpiryDays() {
        return paidCreditExpiryDays;
    }

    public void setPaidCreditExpiryDays(int paidCreditExpiryDays) {
        this.paidCreditExpiryDays = paidCreditExpiryDays;
    }
}