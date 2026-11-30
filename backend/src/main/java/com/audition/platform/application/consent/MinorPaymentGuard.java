package com.audition.platform.application.consent;

import com.audition.platform.application.payment.PaymentGuardProperties;
import com.audition.platform.domain.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * 미성년자 유료 결제(크레딧 구매) 보호. 가입 동의·무료 지원과 별개.
 */
@Component
public class MinorPaymentGuard {

    public static final String CODE = "MINOR_PAYMENT_GUARDIAN_REQUIRED";
    /** 법무 검토 전 유료 결제 일시 중단(미성년 판정 사용자). */
    public static final String MINOR_PAID_PURCHASE_BLOCKED = "MINOR_PAID_PURCHASE_BLOCKED";

    private final UserRepository users;
    private final MinorPolicyService policies;
    private final PaymentGuardProperties paymentGuardProperties;

    public MinorPaymentGuard(
            UserRepository users,
            MinorPolicyService policies,
            PaymentGuardProperties paymentGuardProperties) {
        this.users = users;
        this.policies = policies;
        this.paymentGuardProperties = paymentGuardProperties;
    }

    public void require(UUID userId) {
        if (userId == null) {
            return;
        }
        users.findById(userId).ifPresent(u -> {
            MinorPolicyService.Status status = policies.status(u);
            if (!status.paymentAllowed()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, CODE);
            }
            if (!paymentGuardProperties.isMinorPaidPurchaseAllowed()
                    && status.ageKnown()
                    && status.minor()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, MINOR_PAID_PURCHASE_BLOCKED);
            }
        });
    }
}
