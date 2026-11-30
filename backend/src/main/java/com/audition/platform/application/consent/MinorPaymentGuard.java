package com.audition.platform.application.consent;

import com.audition.platform.application.payment.PaymentGuardProperties;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * 미성년자·미확인 성인 유료 결제(크레딧 구매) 보호. 가입 동의·무료 지원과 별개.
 */
@Component
public class MinorPaymentGuard {

    public static final String CODE = "MINOR_PAYMENT_GUARDIAN_REQUIRED";
    /** 법무 검토 전 유료 결제 일시 중단(미성년 판정 사용자). */
    public static final String MINOR_PAID_PURCHASE_BLOCKED = "MINOR_PAID_PURCHASE_BLOCKED";
    /** 생년월일·국가로 성인 여부를 확인할 수 없으면 유료 구매 불가(fail-closed). */
    public static final String PAID_PURCHASE_ADULT_VERIFICATION_REQUIRED = "PAID_PURCHASE_ADULT_VERIFICATION_REQUIRED";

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
            if (!policyCountryKnown(u) || !status.ageKnown()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, PAID_PURCHASE_ADULT_VERIFICATION_REQUIRED);
            }
            if (!paymentGuardProperties.isMinorPaidPurchaseAllowed()
                    && status.minor()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, MINOR_PAID_PURCHASE_BLOCKED);
            }
        });
    }

  /**
   * 유료 결제 판정에 쓸 국가: 가입·거주·국적 중 하나라도 ISO2가 있어야 한다(OTHER·공백 제외).
   */
  static boolean policyCountryKnown(User u) {
        if (u == null) {
            return false;
        }
        return MinorPolicyService.policyCountry(u.getCountryCode(), u.getResidenceCountry(), u.getNationality()) != null;
    }
}