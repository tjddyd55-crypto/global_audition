package com.audition.platform.application.iap;

import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.application.payment.PaymentCatalogStore;
import com.audition.platform.domain.iap.IapRefundEventRepository;
import com.audition.platform.domain.iap.IapSettlementFactRepository;
import com.audition.platform.domain.iap.IapStoreReceiptRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class IapAdminDashboardService {

    private final PaymentCatalogStore catalog;
    private final IapStoreReceiptRepository receipts;
    private final IapRefundEventRepository refunds;
    private final IapSettlementFactRepository facts;
    private final JdbcTemplate jdbc;

    public IapAdminDashboardService(
            PaymentCatalogStore catalog,
            IapStoreReceiptRepository receipts,
            IapRefundEventRepository refunds,
            IapSettlementFactRepository facts,
            JdbcTemplate jdbc) {
        this.catalog = catalog;
        this.receipts = receipts;
        this.refunds = refunds;
        this.facts = facts;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> summary() {
        SuperAdminAuthHelper.requireSuperAdmin();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("providers", catalog.providers().stream()
                .filter(p -> "GOOGLE_PLAY".equals(p.id()) || "APPLE_IAP".equals(p.id()))
                .map(p -> Map.of(
                        "id", p.id(),
                        "enabled", p.enabled(),
                        "environment", p.environment(),
                        "connectionStatus", p.connectionStatus()))
                .toList());
        body.put("pendingConsume", receipts.findAll().stream()
                .filter(r -> "PENDING".equals(r.getConsumeStatus()))
                .count());
        body.put("failedConsume", receipts.findAll().stream()
                .filter(r -> "FAILED".equals(r.getConsumeStatus()))
                .count());
        body.put("refundEvents", refunds.count());
        body.put("settlementFacts", facts.count());
        body.put("errorsOpen", jdbc.queryForObject("""
                SELECT COUNT(*) FROM payment_error_logs
                WHERE provider_id IN ('GOOGLE_PLAY','APPLE_IAP') AND process_status = 'OPEN'
                """, Long.class));
        body.put("revenueByChannel", jdbc.queryForList("""
                SELECT provider AS channel, environment, COUNT(*) AS orders,
                       COALESCE(SUM(amount), 0) AS usd_total
                FROM payment_orders
                WHERE provider IN ('GOOGLE_PLAY','APPLE_IAP') AND status = 'PAID'
                GROUP BY provider, environment
                ORDER BY provider, environment
                """));
        body.put("liveRevenueByChannel", jdbc.queryForList("""
                SELECT provider AS channel, COUNT(*) AS orders,
                       COALESCE(SUM(amount), 0) AS usd_total
                FROM payment_orders
                WHERE provider IN ('GOOGLE_PLAY','APPLE_IAP') AND status = 'PAID' AND environment = 'LIVE'
                GROUP BY provider
                ORDER BY provider
                """));
        body.put("recentErrors", catalog.recentErrors().stream()
                .filter(e -> "GOOGLE_PLAY".equals(e.providerId()) || "APPLE_IAP".equals(e.providerId()))
                .limit(30)
                .map(e -> recentErrorView(e))
                .toList());
        return body;
    }

    /** Map.of rejects nulls; order_no is null for RTDN auth/parse failures. */
    static Map<String, Object> recentErrorView(PaymentCatalogStore.ErrorLogRow e) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", e.id());
        row.put("orderNo", e.orderNo());
        row.put("providerId", e.providerId());
        row.put("code", e.code());
        row.put("message", e.message());
        row.put("retryable", e.retryable());
        row.put("processStatus", e.processStatus());
        row.put("createdAt", e.createdAt());
        return row;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> recentSettlementFacts(int limit) {
        SuperAdminAuthHelper.requireSuperAdmin();
        int capped = Math.min(Math.max(limit, 1), 200);
        return jdbc.queryForList("""
                SELECT f.id, f.channel, f.phase, f.charge_currency, f.charge_amount_minor,
                       f.credits_issued, f.credits_used, f.store_fee_minor, f.tax_minor,
                       f.refund_minor, f.net_proceeds_minor, f.hq_share_minor, f.country_share_minor,
                       f.fee_source, f.settlement_country, o.order_no, o.environment, f.updated_at
                FROM iap_settlement_facts f
                JOIN payment_orders o ON o.id = f.payment_order_id
                ORDER BY f.updated_at DESC
                LIMIT ?
                """, capped);
    }
}