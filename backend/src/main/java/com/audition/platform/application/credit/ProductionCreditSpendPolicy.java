package com.audition.platform.application.credit;

import com.audition.platform.application.iap.IapTestCreditSpendAllowlist;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 운영에서 TEST/MOCK 크레딧은 기본적으로 실서비스 소비 잔액에서 제외한다.
 * 비운영 환경과 명시적 allowlist 계정만 테스트 크레딧을 쓸 수 있다.
 */
@Component
public class ProductionCreditSpendPolicy {

    private final PaymentEnvironmentGuard paymentEnvironmentGuard;
    private final IapTestCreditSpendAllowlist allowlist;

    public ProductionCreditSpendPolicy(
            PaymentEnvironmentGuard paymentEnvironmentGuard,
            IapTestCreditSpendAllowlist allowlist) {
        this.paymentEnvironmentGuard = paymentEnvironmentGuard;
        this.allowlist = allowlist;
    }

    public boolean testCreditsSpendable(UUID userId) {
        if (!paymentEnvironmentGuard.production()) {
            return true;
        }
        return allowlist.allows(userId);
    }
}
