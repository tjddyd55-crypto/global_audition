package com.audition.platform.application.payment;

import com.audition.platform.application.org.OrgRoles;
import com.audition.platform.domain.payment.CustomerPaymentLinkIssuerGrantRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Component
public class CustomerPaymentLinkAuthHelper {

    private final CustomerPaymentLinkIssuerGrantRepository grants;

    public CustomerPaymentLinkAuthHelper(CustomerPaymentLinkIssuerGrantRepository grants) {
        this.grants = grants;
    }

    public void requireIssuer() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        if (SecurityUtils.hasRole(OrgRoles.SUPER_ADMIN) || SecurityUtils.hasRole(OrgRoles.GLOBAL_SUPER_ADMIN)) {
            return;
        }
        if (grants.existsById(userId)) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "개인 결제 링크 발급 권한이 없습니다.");
    }

    public void requireSuperAdminForSettings() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        if (!SecurityUtils.hasRole("SUPER_ADMIN") && !SecurityUtils.hasRole("GLOBAL_SUPER_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "슈퍼관리자만 접근할 수 있습니다.");
        }
    }
}