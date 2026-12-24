package com.audition.platform.application.iap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

/**
 * 운영에서 TEST/MOCK 크레딧 실서비스 소비를 허용하는 명시적 계정.
 * 비어 있으면 Apple 심사 계정도 잔액 확인만 가능하고 지원 차감은 차단된다.
 */
@Component
public class IapTestCreditSpendAllowlist {

    private final Set<UUID> userIds;

    public IapTestCreditSpendAllowlist(
            @Value("${app.iap.test-credit-spend.user-ids:}") String rawUserIds) {
        this.userIds = IapGoogleTestCheckoutAllowlist.parse(rawUserIds);
    }

    public boolean allows(UUID userId) {
        return userId != null && userIds.contains(userId);
    }
}
