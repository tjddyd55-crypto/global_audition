package com.audition.platform.application.credit;

import com.audition.platform.application.audit.AdminAuditAction;
import com.audition.platform.application.audit.AdminAuditLogService;
import com.audition.platform.infra.SecurityUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Idempotent catalog reconcile. Dev and Prod call the same SQL function; this service does not grant credits.
 */
@Service
public class CreditCatalogSeedService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final AdminAuditLogService audit;

    public CreditCatalogSeedService(JdbcTemplate jdbc, ObjectMapper objectMapper, AdminAuditLogService audit) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.audit = audit;
    }

    @Transactional
    public Map<String, Object> reconcile() {
        SuperAdminAuthHelper.requireSuperAdmin();
        String json = jdbc.queryForObject("SELECT public.reconcile_credit_catalog()::text", String.class);
        Map<String, Object> result = read(json);
        UUID adminId = SecurityUtils.getCurrentUserId();
        if (adminId != null) {
            audit.log(adminId, AdminAuditAction.CREDIT_CATALOG_RECONCILE, "CREDIT_CATALOG", "seed", Map.of(), result);
        }
        return result;
    }

    private Map<String, Object> read(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            throw new IllegalStateException("credit catalog reconcile returned invalid JSON", ex);
        }
    }
}
