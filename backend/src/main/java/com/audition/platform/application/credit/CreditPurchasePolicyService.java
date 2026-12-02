package com.audition.platform.application.credit;

import com.audition.platform.application.audit.AdminAuditAction;
import com.audition.platform.application.audit.AdminAuditLogService;
import com.audition.platform.domain.payment.PlatformPaymentSettings;
import com.audition.platform.domain.payment.PlatformPaymentSettingsRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Minimum paid-credit purchase and personal-link lifetime. Does not change application fees or wallets.
 */
@Service
public class CreditPurchasePolicyService {

    private final PlatformPaymentSettingsRepository settings;
    private final AdminAuditLogService audit;

    public CreditPurchasePolicyService(PlatformPaymentSettingsRepository settings, AdminAuditLogService audit) {
        this.settings = settings;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> current() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return view(load());
    }

    @Transactional
    public Map<String, Object> update(int minCreditPurchase, int linkTtlHours) {
        SuperAdminAuthHelper.requireSuperAdmin();
        if (minCreditPurchase < 1 || minCreditPurchase > 100000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "최소 구매 크레딧은 1 이상이어야 합니다.");
        }
        if (linkTtlHours < 1 || linkTtlHours > 720) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "개인 결제 링크 유효 시간은 1~720시간입니다.");
        }
        PlatformPaymentSettings row = load();
        Map<String, Object> before = view(row);
        row.setMinCreditPurchase(minCreditPurchase);
        row.setCustomerPaymentLinkTtlHours(linkTtlHours);
        row.setUpdatedAt(Instant.now());
        UUID adminId = SecurityUtils.getCurrentUserId();
        row.setUpdatedBy(adminId);
        settings.save(row);
        Map<String, Object> after = view(row);
        if (adminId != null) {
            audit.log(adminId, AdminAuditAction.CREDIT_PURCHASE_POLICY_UPDATE, "CREDIT_PURCHASE_POLICY", "1", before, after);
        }
        return after;
    }

    private PlatformPaymentSettings load() {
        return settings.findById(CreditProductPolicy.SETTINGS_ID)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "결제 설정 행이 없습니다."));
    }

    private static Map<String, Object> view(PlatformPaymentSettings row) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("minCreditPurchase", row.getMinCreditPurchase());
        body.put("customerPaymentLinkTtlHours", row.getCustomerPaymentLinkTtlHours());
        body.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
        body.put("updatedBy", row.getUpdatedBy() == null ? null : row.getUpdatedBy().toString());
        body.put("separateFromApplicationFee", true);
        return body;
    }
}
