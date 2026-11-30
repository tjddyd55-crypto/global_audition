package com.audition.platform.application.payment;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment")
public class PaymentGuardProperties {

    /**
     * false(기본): 법무 검토 전까지 시스템이 미성년으로 판정한 사용자의 유료 크레딧 구매 차단.
     * 가입·무료 지원·무료 크레딧과 별개.
     */
    private boolean minorPaidPurchaseAllowed = false;

    public boolean isMinorPaidPurchaseAllowed() {
        return minorPaidPurchaseAllowed;
    }

    public void setMinorPaidPurchaseAllowed(boolean minorPaidPurchaseAllowed) {
        this.minorPaidPurchaseAllowed = minorPaidPurchaseAllowed;
    }
}