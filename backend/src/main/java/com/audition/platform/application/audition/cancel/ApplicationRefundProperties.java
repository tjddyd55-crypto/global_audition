package com.audition.platform.application.audition.cancel;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 오디션 취소 반환 설정. 유효기간·자발 철회는 법무 검토 후 조정.
 */
@Component
@ConfigurationProperties(prefix = "app.application-refund")
public class ApplicationRefundProperties {

    /** 지원자 자발 철회 자동 반환 — 기본 비활성(정책 확정). */
    private boolean voluntaryRefundEnabled;

    /**
     * 유상 lot 복원 시 만료 연장 일수(0=원 lot 시점 그대로 replay). 기본 365일 연장 안전값.
     */
    private int paidLotExtensionDays = 365;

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
}