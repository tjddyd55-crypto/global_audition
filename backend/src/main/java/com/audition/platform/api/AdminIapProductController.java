package com.audition.platform.api;

import com.audition.platform.application.iap.IapAdminDashboardService;
import com.audition.platform.application.iap.IapAdminService;
import com.audition.platform.application.iap.IapRefundService;
import com.audition.platform.application.iap.IapReprocessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/iap")
public class AdminIapProductController {

    private final IapAdminService admin;
    private final IapRefundService refunds;
    private final IapReprocessService reprocess;
    private final IapAdminDashboardService dashboard;

    public AdminIapProductController(
            IapAdminService admin,
            IapRefundService refunds,
            IapReprocessService reprocess,
            IapAdminDashboardService dashboard) {
        this.admin = admin;
        this.refunds = refunds;
        this.reprocess = reprocess;
        this.dashboard = dashboard;
    }

    @GetMapping("/products")
    public List<Map<String, Object>> products() {
        return admin.list();
    }

    @PutMapping("/products")
    public Map<String, Object> upsert(@RequestBody UpsertBody body) {
        return admin.upsert(new IapAdminService.IapProductUpsert(
                body.creditPackageId(),
                body.googleProductId(),
                body.appleProductId(),
                body.googleEnabled(),
                body.appleEnabled(),
                body.sortOrder(),
                body.active(),
                body.notes(),
                body.googleRegistrationStatus(),
                body.appleRegistrationStatus(),
                body.androidTargetPriceUsd(),
                body.iosTargetPriceUsd(),
                body.androidRecordedPriceAmount(),
                body.androidRecordedPriceCurrency(),
                body.iosRecordedPriceAmount(),
                body.iosRecordedPriceCurrency()));
    }

    @GetMapping("/connection")
    public Map<String, Object> connection() {
        return admin.connectionStatus();
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboardView() {
        return dashboard.summary();
    }

    @GetMapping("/settlement-facts")
    public List<Map<String, Object>> settlementFacts(@org.springframework.web.bind.annotation.RequestParam(defaultValue = "50") int limit) {
        return dashboard.recentSettlementFacts(limit);
    }

    @GetMapping("/refunds")
    public List<Map<String, Object>> refunds() {
        return refunds.recentRefunds();
    }

    @GetMapping("/pending-consumes")
    public List<Map<String, Object>> pendingConsumes() {
        return reprocess.pendingConsumes();
    }

    @PostMapping("/orders/{orderNo}/reverify")
    public Map<String, Object> reverify(@PathVariable String orderNo) {
        return reprocess.adminReverify(orderNo);
    }

    @PostMapping("/receipts/{receiptId}/server-consume-retry")
    public Map<String, Object> retryServerConsume(@PathVariable UUID receiptId) {
        return reprocess.adminRetryServerConsume(receiptId);
    }

    public record UpsertBody(
            UUID creditPackageId,
            String googleProductId,
            String appleProductId,
            boolean googleEnabled,
            boolean appleEnabled,
            int sortOrder,
            boolean active,
            String notes,
            String googleRegistrationStatus,
            String appleRegistrationStatus,
            java.math.BigDecimal androidTargetPriceUsd,
            java.math.BigDecimal iosTargetPriceUsd,
            java.math.BigDecimal androidRecordedPriceAmount,
            String androidRecordedPriceCurrency,
            java.math.BigDecimal iosRecordedPriceAmount,
            String iosRecordedPriceCurrency) {}
}