package com.audition.platform.application.payment;

import com.audition.platform.application.audit.AdminAuditAction;
import com.audition.platform.application.audit.AdminAuditLogService;
import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.domain.payment.PlatformStoreFeePolicy;
import com.audition.platform.domain.payment.PlatformStoreFeePolicyRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Planning fee rate per store. Settlement keeps using provider-reported fees, never this rate.
 */
@Service
public class StoreFeePolicyService {

    private final PlatformStoreFeePolicyRepository policies;
    private final AdminAuditLogService audit;

    public StoreFeePolicyService(PlatformStoreFeePolicyRepository policies, AdminAuditLogService audit) {
        this.policies = policies;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return policies.findAll().stream().map(StoreFeePolicyService::view).toList();
    }

    @Transactional
    public Map<String, Object> update(String platform, Integer feeRateBps, String programStatus, String notes) {
        SuperAdminAuthHelper.requireSuperAdmin();
        String key = normalizePlatform(platform);
        String status = normalizeStatus(programStatus);
        if (feeRateBps != null && (feeRateBps < 0 || feeRateBps > 10000)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "수수료율(bps)은 0~10000 입니다.");
        }
        if ("CONFIRMED".equals(status) && feeRateBps == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "확정 상태에는 수수료율이 필요합니다. 스토어 가격은 바뀌지 않습니다.");
        }
        PlatformStoreFeePolicy row = policies.findById(key).orElseGet(() -> {
            PlatformStoreFeePolicy created = new PlatformStoreFeePolicy();
            created.setPlatform(key);
            return created;
        });
        Map<String, Object> before = view(row);
        row.setFeeRateBps(feeRateBps);
        row.setProgramStatus(status);
        row.setNotes(blankToNull(notes));
        row.setUpdatedAt(Instant.now());
        UUID adminId = SecurityUtils.getCurrentUserId();
        row.setUpdatedBy(adminId);
        policies.save(row);
        Map<String, Object> after = view(row);
        if (adminId != null) {
            audit.log(adminId, AdminAuditAction.STORE_FEE_POLICY_UPDATE, "STORE_FEE_POLICY", key, before, after);
        }
        return after;
    }

    private static String normalizePlatform(String platform) {
        if (platform == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "플랫폼은 ANDROID 또는 IOS 입니다.");
        }
        String key = platform.trim().toUpperCase(Locale.ROOT);
        if (!"ANDROID".equals(key) && !"IOS".equals(key)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "플랫폼은 ANDROID 또는 IOS 입니다.");
        }
        return key;
    }

    private static String normalizeStatus(String programStatus) {
        String status = programStatus == null ? "UNCONFIRMED" : programStatus.trim().toUpperCase(Locale.ROOT);
        if (!"UNCONFIRMED".equals(status) && !"CONFIRMED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "상태는 UNCONFIRMED 또는 CONFIRMED 입니다.");
        }
        return status;
    }

    private static Map<String, Object> view(PlatformStoreFeePolicy row) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("platform", row.getPlatform());
        body.put("feeRateBps", row.getFeeRateBps());
        body.put("programStatus", row.getProgramStatus());
        body.put("confirmed", "CONFIRMED".equals(row.getProgramStatus()));
        body.put("notes", row.getNotes());
        body.put("usedAsSettlementFee", false);
        body.put("changesStorePrice", false);
        body.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
        body.put("updatedBy", row.getUpdatedBy() == null ? null : row.getUpdatedBy().toString());
        return body;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
