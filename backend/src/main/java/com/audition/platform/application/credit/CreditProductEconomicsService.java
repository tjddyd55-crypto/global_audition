package com.audition.platform.application.credit;

import com.audition.platform.domain.credit.CreditPackage;
import com.audition.platform.domain.credit.CreditPackageRepository;
import com.audition.platform.domain.iap.IapStoreProduct;
import com.audition.platform.domain.iap.IapStoreProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Read model. Expected store-fee rates are not applied. Confirmed numbers come from recorded facts only.
 */
@Service
public class CreditProductEconomicsService {

    private final CreditPackageRepository packages;
    private final IapStoreProductRepository storeProducts;
    private final JdbcTemplate jdbc;

    public CreditProductEconomicsService(
            CreditPackageRepository packages,
            IapStoreProductRepository storeProducts,
            JdbcTemplate jdbc) {
        this.packages = packages;
        this.storeProducts = storeProducts;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> forPackage(UUID packageId) {
        SuperAdminAuthHelper.requireSuperAdmin();
        CreditPackage pkg = packages.findById(packageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "패키지를 찾을 수 없습니다."));
        IapStoreProduct store = storeProducts.findByCreditPackageId(packageId).orElse(null);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("packageId", packageId.toString());
        body.put("productCode", pkg.getProductCode());
        body.put("credits", pkg.getCredits());
        body.put("webPriceUsd", pkg.getPrice());
        body.put("targetFeeRateUsedAsSettlement", false);
        body.put("channels", channelSales(packageId));
        body.put("storeFacts", storeFacts(packageId));
        body.put("usedCreditAttribution", usedCreditAttribution(packageId));
        body.put("storePlan", storePlan(store));
        return body;
    }

    private List<Map<String, Object>> channelSales(UUID packageId) {
        return jdbc.query("""
                SELECT COALESCE(sale_channel, provider) AS channel,
                       currency,
                       COUNT(*) FILTER (WHERE status = 'PAID') AS units_sold,
                       COALESCE(SUM(amount) FILTER (WHERE status = 'PAID'), 0) AS gross_amount,
                       COALESCE(SUM(credits) FILTER (WHERE status = 'PAID'), 0) AS credits_granted,
                       COALESCE(SUM(refunded_credits), 0) AS credits_refunded,
                       COALESCE(SUM(refunded_minor), 0) AS refund_minor
                FROM payment_orders
                WHERE package_id = ?
                  AND (environment IS NULL OR environment = 'LIVE')
                GROUP BY 1, 2
                ORDER BY 1
                """, (rs, row) -> {
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("channel", rs.getString("channel"));
            line.put("currency", rs.getString("currency"));
            line.put("unitsSold", rs.getLong("units_sold"));
            line.put("grossAmount", rs.getBigDecimal("gross_amount"));
            line.put("creditsGranted", rs.getLong("credits_granted"));
            line.put("creditsRefunded", rs.getLong("credits_refunded"));
            line.put("refundMinor", rs.getLong("refund_minor"));
            line.put("expectedStoreFee", null);
            line.put("feeBasis", "NOT_RECORDED");
            return line;
        }, packageId);
    }

    private List<Map<String, Object>> storeFacts(UUID packageId) {
        return jdbc.query("""
                SELECT f.channel,
                       f.phase,
                       f.fee_source,
                       f.charge_currency,
                       COALESCE(SUM(f.charge_amount_minor), 0) AS gross_minor,
                       COALESCE(SUM(f.credits_issued), 0) AS credits_granted,
                       COALESCE(SUM(f.credits_used), 0) AS credits_used,
                       COALESCE(SUM(f.store_fee_minor), 0) AS store_fee_minor,
                       COUNT(f.store_fee_minor) AS store_fee_rows,
                       COALESCE(SUM(f.tax_minor), 0) AS tax_minor,
                       COALESCE(SUM(f.refund_minor), 0) AS refund_minor,
                       COALESCE(SUM(f.net_proceeds_minor), 0) AS net_minor,
                       COUNT(f.net_proceeds_minor) AS net_rows,
                       COALESCE(SUM(f.hq_share_minor), 0) AS hq_minor,
                       COALESCE(SUM(f.country_share_minor), 0) AS operator_minor
                FROM iap_settlement_facts f
                JOIN payment_orders o ON o.id = f.payment_order_id
                WHERE o.package_id = ?
                  AND o.environment = 'LIVE'
                GROUP BY f.channel, f.phase, f.fee_source, f.charge_currency
                ORDER BY f.channel, f.phase
                """, (rs, row) -> {
            Map<String, Object> line = new LinkedHashMap<>();
            boolean expected = "EXPECTED".equals(rs.getString("phase"));
            line.put("channel", rs.getString("channel"));
            line.put("phase", rs.getString("phase"));
            line.put("feeSource", rs.getString("fee_source"));
            line.put("currency", rs.getString("charge_currency"));
            line.put("grossMinor", rs.getLong("gross_minor"));
            line.put("creditsGranted", rs.getLong("credits_granted"));
            line.put("creditsUsed", rs.getLong("credits_used"));
            line.put("creditsUnused", Math.max(0, rs.getLong("credits_granted") - rs.getLong("credits_used")));
            line.put("storeFeeMinor", rs.getLong("store_fee_rows") == 0 ? null : rs.getLong("store_fee_minor"));
            line.put("taxMinor", rs.getLong("tax_minor"));
            line.put("refundMinor", rs.getLong("refund_minor"));
            line.put(expected ? "expectedNetMinor" : "confirmedNetMinor",
                    rs.getLong("net_rows") == 0 ? null : rs.getLong("net_minor"));
            line.put("hqShareMinor", rs.getLong("hq_minor"));
            line.put("operatorShareMinor", rs.getLong("operator_minor"));
            line.put("targetFeeRateApplied", false);
            return line;
        }, packageId);
    }

    private Map<String, Object> usedCreditAttribution(UUID packageId) {
        Map<String, Object> body = jdbc.query("""
                SELECT COALESCE(SUM(ra.applied_fee_usd) FILTER (WHERE ra.line_kind = 'REVENUE'), 0) AS attributed_usd,
                       COALESCE(SUM(ra.applied_fee_usd) FILTER (WHERE ra.line_kind = 'REFUND'), 0) AS refund_usd,
                       COUNT(*) FILTER (WHERE ra.confirmation_state = 'ATTRIBUTED' AND ra.line_kind = 'REVENUE') AS confirmed_rows,
                       COUNT(*) FILTER (WHERE ra.line_kind = 'REVENUE') AS revenue_rows
                FROM revenue_attributions ra
                JOIN payment_orders po ON po.id = ra.payment_order_id
                WHERE po.package_id = ?
                """, rs -> {
            if (!rs.next()) {
                return emptyAttribution();
            }
            long attributed = rs.getLong("attributed_usd");
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("basis", "USED_PAID_CREDIT");
            line.put("excludesPoint", true);
            line.put("attributedUsd", attributed);
            line.put("refundUsd", rs.getLong("refund_usd"));
            line.put("revenueRows", rs.getLong("revenue_rows"));
            line.put("confirmedRows", rs.getLong("confirmed_rows"));
            line.put("hqShareUsd", attributed * 60 / 100);
            line.put("operatorShareUsd", attributed - (attributed * 60 / 100));
            line.put("shareBasis", "EXISTING_60_40_ON_ATTRIBUTED_USED_CREDIT");
            line.put("targetFeeRateApplied", false);
            return line;
        }, packageId);
        return body == null ? emptyAttribution() : body;
    }

    private static Map<String, Object> emptyAttribution() {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("basis", "USED_PAID_CREDIT");
        line.put("excludesPoint", true);
        line.put("attributedUsd", 0);
        line.put("refundUsd", 0);
        line.put("revenueRows", 0);
        line.put("confirmedRows", 0);
        line.put("hqShareUsd", 0);
        line.put("operatorShareUsd", 0);
        line.put("shareBasis", "EXISTING_60_40_ON_ATTRIBUTED_USED_CREDIT");
        line.put("targetFeeRateApplied", false);
        return line;
    }

    private static Map<String, Object> storePlan(IapStoreProduct store) {
        Map<String, Object> plan = new LinkedHashMap<>();
        if (store == null) {
            plan.put("mapped", false);
            return plan;
        }
        plan.put("mapped", true);
        plan.put("androidTargetPriceUsd", store.getAndroidTargetPriceUsd());
        plan.put("iosTargetPriceUsd", store.getIosTargetPriceUsd());
        plan.put("targetPriceBasis", store.getTargetPriceBasis());
        plan.put("example15Usd", store.getPriceExample15Usd());
        plan.put("example30Usd", store.getPriceExample30Usd());
        plan.put("exampleLabel", "제안가(미확정). 스토어 가격이 아니며 정산 수수료로 쓰지 않습니다.");
        plan.put("androidRecordedPrice", recorded(store.getAndroidRecordedPriceAmount(), store.getAndroidRecordedPriceCurrency()));
        plan.put("iosRecordedPrice", recorded(store.getIosRecordedPriceAmount(), store.getIosRecordedPriceCurrency()));
        plan.put("recordedPriceLabel", "관리자가 기록한 스토어 가격. 스토어와 동기화되지 않습니다.");
        plan.put("googleRegistrationStatus", store.getGoogleRegistrationStatus());
        plan.put("appleRegistrationStatus", store.getAppleRegistrationStatus());
        return plan;
    }

    private static Map<String, Object> recorded(java.math.BigDecimal amount, String currency) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", amount);
        body.put("currency", currency);
        body.put("source", "ADMIN_RECORDED");
        return body;
    }
}
