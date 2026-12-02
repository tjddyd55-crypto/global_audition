package com.audition.platform.application.audition.cancel;

import com.audition.platform.api.dto.CreateApplicationRequest;
import com.audition.platform.application.applications.ApplicationSubmitService;
import com.audition.platform.application.credit.CreditGrantReason;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.me.MeApplicationService;
import com.audition.platform.application.org.*;
import com.audition.platform.application.org.ContractService.ContractView;
import com.audition.platform.application.org.ContractService.Draft;
import com.audition.platform.application.org.CrmService.AgencyDraft;
import com.audition.platform.application.org.JdbcCrmStore.AgencyRow;
import com.audition.platform.application.org.SettlementService.SettlementView;
import com.audition.platform.application.payment.PaymentService;
import com.audition.platform.application.points.PointPolicies;
import com.audition.platform.application.points.PointPolicies.Settings;
import com.audition.platform.application.points.PointWallet;
import com.audition.platform.application.points.PointsService;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
})
class AuditionCancelRefundIT {

    private static final String COUNTRY = "AC";
    private static final String VIDEO_URL = "https://www.youtube.com/watch?v=dQw4w9WgXcQ";
    private static final Instant OCTOBER_APPLY_USE_AT =
            OffsetDateTime.parse("2026-10-16T12:00:00Z").toInstant();
    private static final Instant OCTOBER_FREE_GRANT_AT =
            OffsetDateTime.parse("2026-10-02T00:00:00Z").toInstant();

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationSubmitService submit;
    @Autowired private CreditService credits;
    @Autowired private AuditionCancelService cancelService;
    @Autowired private ApplicationRefundService refundService;
    @Autowired private MeApplicationService meApplications;
    @Autowired private PaymentService payments;
    @Autowired private PaymentOrderRepository paymentOrders;
    @Autowired private PointPolicies pointPolicies;
    @Autowired private PointsService points;
    @Autowired private PointWallet wallets;
    @Autowired private CountryOrgService countries;
    @Autowired private CrmService crm;
    @Autowired private ContractService contracts;
    @Autowired private AttributionService attributions;
    @Autowired private SettlementService settlements;
    @Autowired private ApplicationRefundProperties refundProperties;
    @Autowired private JdbcCreditLotStore lots;

    private long originalFee;
    private Settings originalPointSettings;

    @BeforeEach
    void rememberGlobals() {
        originalFee = jdbc.queryForObject("SELECT amount_usd FROM platform_application_fee WHERE id = 1", Long.class);
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
        originalPointSettings = pointPolicies.settings();
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE platform_application_fee SET amount_usd = ? WHERE id = 1", originalFee);
        restorePointSettings();
        jdbc.update("DELETE FROM audition_cancel_settlement_adjustments WHERE application_refund_id IN "
                + "(SELECT id FROM application_refunds WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')))");
        jdbc.update("DELETE FROM application_credit_refund_restores WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM application_refunds WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM user_notifications WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM payment_refunds WHERE order_id IN (SELECT id FROM payment_orders WHERE user_id IN "
                + "(SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM payout_fx_audit WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM payout_fx_records WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM settlement_adjustments WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM settlement_lines WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM monthly_settlements WHERE country_code = ?", COUNTRY);
        jdbc.update("""
                DELETE FROM revenue_attributions
                WHERE trim(attributed_country) = ?
                   OR credit_transaction_id IN (SELECT id FROM credit_transactions WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))
                   OR payment_order_id IN (SELECT id FROM payment_orders WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))
                   OR application_id IN (SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))
                """, COUNTRY);
        jdbc.update("DELETE FROM point_entries WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM application_sns_links WHERE application_id IN (SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM application_videos WHERE application_id IN (SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM auditions WHERE owner_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test') OR posting_branch_id IN (SELECT id FROM crm_agencies WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM contract_documents WHERE contract_id IN (SELECT id FROM contracts WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM contract_versions WHERE contract_id IN (SELECT id FROM contracts WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM contracts WHERE country_code = ?", COUNTRY);
        jdbc.update("DELETE FROM crm_activities WHERE country_code = ?", COUNTRY);
        jdbc.update("DELETE FROM crm_approval_events WHERE crm_agency_id IN (SELECT id FROM crm_agencies WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM crm_stage_events WHERE crm_agency_id IN (SELECT id FROM crm_agencies WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM crm_agencies WHERE country_code = ?", COUNTRY);
        jdbc.update("DELETE FROM credit_lot_allocations WHERE usage_credit_transaction_id IN (SELECT id FROM credit_transactions WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM credit_packages WHERE name LIKE 'acr-%'");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM users WHERE email LIKE '%@acr.test'");
        jdbc.update("DELETE FROM countries WHERE code = ?", COUNTRY);
        lots.rebuild();
    }

    @Test
    void agencyCancelRefundsCreditsAndBlocksReapply() {
        setFee(3);
        UUID agency = user("agency", "AGENCY");
        UUID applicant = user("applicant", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(applicant);
        credits.grantCredits(applicant, 10, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        long before = credits.getBalance(applicant);
        var app = submit.submitApplication(request(audition));
        assertTrue(before > credits.getBalance(applicant));
        asAgency(agency);
        cancelService.cancel(audition, "schedule conflict");
        asApplicant(applicant);
        assertEquals(before, credits.getBalance(applicant));
        assertEquals("SUCCEEDED", jdbc.queryForObject(
                "SELECT status FROM application_refunds WHERE application_id = ?", String.class, app.getId()));
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM auditions WHERE id = ?", String.class, audition));
        assertThrows(ResponseStatusException.class, () -> submit.submitApplication(request(audition)));
        asAgency(agency);
        ResponseStatusException again = assertThrows(ResponseStatusException.class,
                () -> cancelService.cancel(audition, "again"));
        assertEquals("AUDITION_ALREADY_CANCELLED", again.getReason());
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM application_refunds WHERE application_id = ? AND status = 'SUCCEEDED'",
                Integer.class, app.getId()));
    }

    @Test
    void refundIsIdempotentPerApplication() {
        setFee(3);
        UUID agency = user("agency2", "AGENCY");
        UUID applicant = user("app2", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(applicant);
        credits.grantCredits(applicant, 5, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        var app = submit.submitApplication(request(audition));
        asAgency(agency);
        refundService.refundApplication(app.getId(), audition, agency, "test");
        long bal = credits.getBalance(applicant);
        refundService.refundApplication(app.getId(), audition, agency, "test");
        assertEquals(bal, credits.getBalance(applicant));
    }

    @Test
    void pointFullRefund() {
        setFee(3);
        UUID hq = user("hq-pt", "SUPER_ADMIN");
        UUID agency = user("agency-pt", "AGENCY");
        UUID applicant = user("app-pt", "APPLICANT");
        UUID audition = audition(agency);
        asSuper(hq);
        pointPolicies.updateSettings(new Settings(true, false, true, true, 300));
        points.adjust(new PointsService.Adjustment(applicant, UUID.randomUUID(), 500, "IT seed", null));
        asApplicant(applicant);
        CreateApplicationRequest body = request(audition);
        body.setPaymentMethod("POINT");
        body.setExpectedPointCost(300L);
        var app = submit.submitApplication(body);
        assertEquals(200, wallets.read(applicant).balance());
        asAgency(agency);
        cancelService.cancel(audition, "point refund");
        assertEquals(500, wallets.read(applicant).balance());
        assertEquals("SUCCEEDED", jdbc.queryForObject(
                "SELECT status FROM application_refunds WHERE application_id = ?", String.class, app.getId()));
        assertEquals("POINT", jdbc.queryForObject(
                "SELECT payment_rail FROM application_refunds WHERE application_id = ?", String.class, app.getId()));
        assertEquals(300L, jdbc.queryForObject(
                "SELECT point_amount_restored FROM application_refunds WHERE application_id = ?", Long.class, app.getId()));
    }

    @Test
    void previewMatchesMockPaidAndAdminGrantWithoutManualRebuild() {
        setFee(1);
        UUID agency = user("agency-dev-prev", "AGENCY");
        UUID freeApplicant = user("app-admin-grant", "APPLICANT");
        UUID paidApplicant = user("app-mock-paid", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(freeApplicant);
        credits.grantCredits(freeApplicant, 1, CreditGrantReason.ADMIN_GRANT, "free", agency, "free");
        submit.submitApplication(request(audition));
        UUID packageId = insertPackage("acr-dev-mock", 5);
        UUID paymentId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at, environment
                ) VALUES (?, ?, ?, ?, 'MOCK', 5, 'USD', 'PAID', 5, 0, ?, 'TEST')
                """, paymentId, "ACR-DEV-" + paymentId, paidApplicant, packageId,
                Timestamp.from(OffsetDateTime.parse("2026-10-04T00:00:00Z").toInstant()));
        credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
        asApplicant(paidApplicant);
        submit.submitApplication(request(audition));
        asAgency(agency);
        AuditionCancelService.AuditionCancelPreview preview = cancelService.preview(audition);
        assertEquals(2, preview.totalApplications());
        assertEquals(2, preview.refundTargets());
        assertEquals(1, preview.paidCredits(), "preview must attribute MOCK-paid application fee to PAID");
        assertEquals(1, preview.freeCredits(), "preview must attribute ADMIN_GRANT application fee to FREE");
        cancelService.cancel(audition, "dev-preview-fix");
        long sumPaid = jdbc.queryForObject(
                "SELECT COALESCE(SUM(credit_paid_restored),0) FROM application_refunds WHERE audition_id = ?",
                Long.class, audition);
        long sumFree = jdbc.queryForObject(
                "SELECT COALESCE(SUM(credit_free_restored),0) FROM application_refunds WHERE audition_id = ?",
                Long.class, audition);
        assertEquals(preview.paidCredits(), sumPaid);
        assertEquals(preview.freeCredits(), sumFree);
    }

    @Test
    void paidAndFreeBucketsPreservedInRestores() {
        setFee(3);
        UUID agency = user("agency-mix", "AGENCY");
        UUID applicant = user("app-mix", "APPLICANT");
        UUID audition = audition(agency);
        credits.grantCredits(applicant, 2, CreditGrantReason.ADMIN_GRANT, "free", agency, "free");
        UUID packageId = insertPackage("acr-mix", 10);
        UUID paymentId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at
                ) VALUES (?, ?, ?, ?, 'TEST', 10, 'USD', 'PAID', 10, 0, ?)
                """, paymentId, "ACR-MIX-" + paymentId, applicant, packageId,
                Timestamp.from(OffsetDateTime.parse("2026-10-04T00:00:00Z").toInstant()));
        credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
        lots.rebuild();
        asApplicant(applicant);
        submit.submitApplication(request(audition));
        placeFreeGrantBeforeOctoberUse(applicant);
        placeAuditionApplyUseInOctober(applicant);
        asAgency(agency);
        cancelService.cancel(audition, "mixed buckets");
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM application_credit_refund_restores WHERE bucket = 'FREE'", Integer.class));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM application_credit_refund_restores WHERE bucket = 'PAID'", Integer.class));
        assertEquals(2L, jdbc.queryForObject(
                "SELECT credits FROM application_credit_refund_restores WHERE bucket = 'FREE' LIMIT 1", Long.class));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT credits FROM application_credit_refund_restores WHERE bucket = 'PAID' LIMIT 1", Long.class));
    }

    @Test
    void zeroFeeApplyThenCancelRefundsNone() {
        setFee(0);
        UUID agency = user("agency-zero", "AGENCY");
        UUID applicant = user("app-zero", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(applicant);
        credits.grantCredits(applicant, 1, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        var app = submit.submitApplication(request(audition));
        asAgency(agency);
        cancelService.cancel(audition, "zero fee");
        assertEquals("SUCCEEDED", jdbc.queryForObject(
                "SELECT status FROM application_refunds WHERE application_id = ?", String.class, app.getId()));
        assertEquals("NONE", jdbc.queryForObject(
                "SELECT payment_rail FROM application_refunds WHERE application_id = ?", String.class, app.getId()));
        assertEquals(0L, jdbc.queryForObject(
                "SELECT credit_paid_restored + credit_free_restored FROM application_refunds WHERE application_id = ?",
                Long.class, app.getId()));
    }

    @Test
    void bulkThreeApplicantsCancel() {
        setFee(2);
        UUID agency = user("agency-bulk", "AGENCY");
        UUID audition = audition(agency);
        List<UUID> appIds = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            UUID applicant = user("bulk-" + i, "APPLICANT");
            asApplicant(applicant);
            credits.grantCredits(applicant, 5, CreditGrantReason.ADMIN_GRANT, "bulk", null, "it");
            appIds.add(submit.submitApplication(request(audition)).getId());
        }
        asAgency(agency);
        AuditionCancelService.AuditionCancelResult result = cancelService.cancel(audition, "bulk");
        assertEquals(3, result.refundsSucceeded());
        assertEquals(0, result.refundsFailed());
        assertEquals(3, jdbc.queryForObject(
                "SELECT COUNT(*) FROM application_refunds WHERE audition_id = ? AND status = 'SUCCEEDED'",
                Integer.class, audition));
        for (UUID appId : appIds) {
            assertEquals("SUCCEEDED", jdbc.queryForObject(
                    "SELECT status FROM application_refunds WHERE application_id = ?", String.class, appId));
        }
    }

    @Test
    void previewTotalsMatchSumAfterCancel() {
        setFee(3);
        UUID hq = user("hq-prev", "SUPER_ADMIN");
        UUID owner = user("agency-prev", "AGENCY");
        UUID paidApplicant = user("app-paid-prev", "APPLICANT");
        UUID freeApplicant = user("app-free-prev", "APPLICANT");
        UUID pointApplicant = user("app-pt-prev", "APPLICANT");
        OrgSetup org = bootstrapSettlementOrg(hq, owner);
        UUID audition = audition(owner, org.branchId());
        asSuper(hq);
        pointPolicies.updateSettings(new Settings(true, false, true, true, 300));
        points.adjust(new PointsService.Adjustment(pointApplicant, UUID.randomUUID(), 400, "IT", null));
        credits.grantCredits(freeApplicant, 3, CreditGrantReason.ADMIN_GRANT, "free", hq, "free");
        UUID packageId = insertPackage("acr-prev-paid", 5);
        UUID paymentId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at
                ) VALUES (?, ?, ?, ?, 'TEST', 5, 'USD', 'PAID', 5, 0, ?)
                """, paymentId, "ACR-PREV-" + paymentId, paidApplicant, packageId,
                Timestamp.from(OffsetDateTime.parse("2026-10-03T00:00:00Z").toInstant()));
        credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
        asApplicant(pointApplicant);
        CreateApplicationRequest pointReq = request(audition);
        pointReq.setPaymentMethod("POINT");
        pointReq.setExpectedPointCost(300L);
        submit.submitApplication(pointReq);
        asApplicant(freeApplicant);
        submit.submitApplication(request(audition));
        asApplicant(paidApplicant);
        submit.submitApplication(request(audition));
        placeAuditionApplyUseInOctober(paidApplicant);
        asSuper(hq);
        attributions.reconcileApplyUses();
        SettlementView stored = settlements.calculate(COUNTRY, org.contractId(), "2026-10");
        settlements.submitReview(stored.id());
        settlements.approve(stored.id());
        asAgency(owner);
        AuditionCancelService.AuditionCancelPreview preview = cancelService.preview(audition);
        assertEquals(3, preview.totalApplications());
        assertEquals(3, preview.refundTargets());
        assertTrue(preview.paidCredits() > 0);
        assertTrue(preview.freeCredits() > 0);
        assertTrue(preview.points() > 0);
        assertTrue(preview.settlementAdjustmentUsd() < 0);
        cancelService.cancel(audition, "preview parity");
        long sumPaid = jdbc.queryForObject(
                "SELECT COALESCE(SUM(credit_paid_restored),0) FROM application_refunds WHERE audition_id = ?",
                Long.class, audition);
        long sumFree = jdbc.queryForObject(
                "SELECT COALESCE(SUM(credit_free_restored),0) FROM application_refunds WHERE audition_id = ?",
                Long.class, audition);
        long sumPoints = jdbc.queryForObject(
                "SELECT COALESCE(SUM(point_amount_restored),0) FROM application_refunds WHERE audition_id = ?",
                Long.class, audition);
        assertEquals(preview.paidCredits(), sumPaid);
        assertEquals(preview.freeCredits(), sumFree);
        assertEquals(preview.points(), sumPoints);
    }

    @Test
    void closedWithoutCancelSkipsRefundsExplicitCancelRefunds() {
        setFee(2);
        UUID agency = user("agency-closed", "AGENCY");
        UUID applicant = user("app-closed", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(applicant);
        credits.grantCredits(applicant, 5, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        var app = submit.submitApplication(request(audition));
        jdbc.update("UPDATE auditions SET status = 'CLOSED' WHERE id = ?", audition);
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM application_refunds WHERE application_id = ?", Integer.class, app.getId()));
        asAgency(agency);
        cancelService.cancel(audition, "closed then cancel");
        assertEquals("SUCCEEDED", jdbc.queryForObject(
                "SELECT status FROM application_refunds WHERE application_id = ?", String.class, app.getId()));
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM auditions WHERE id = ?", String.class, audition));
    }

    @Test
    void otherAgencyForbiddenApplicantCannotCancel() {
        setFee(2);
        UUID owner = user("owner-403", "AGENCY");
        UUID otherAgency = user("other-403", "AGENCY");
        UUID applicant = user("app-403", "APPLICANT");
        UUID audition = audition(owner);
        asApplicant(applicant);
        credits.grantCredits(applicant, 5, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        submit.submitApplication(request(audition));
        asAgency(otherAgency);
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> cancelService.cancel(audition, "not owner"));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        asApplicant(applicant);
        ResponseStatusException applicantDenied = assertThrows(ResponseStatusException.class,
                () -> cancelService.cancel(audition, "applicant"));
        assertEquals(HttpStatus.FORBIDDEN, applicantDenied.getStatusCode());
    }

    @Test
    void meApplicationListShowsRefundAndCancelledAudition() {
        setFee(2);
        UUID agency = user("agency-me", "AGENCY");
        UUID applicant = user("app-me", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(applicant);
        credits.grantCredits(applicant, 5, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        submit.submitApplication(request(audition));
        asAgency(agency);
        cancelService.cancel(audition, "me list");
        asApplicant(applicant);
        var page = meApplications.listApplications();
        assertEquals(1, page.getTotal());
        var item = page.getItems().get(0);
        assertEquals("SUCCEEDED", item.getRefundStatus());
        assertEquals("CANCELLED", item.getAuditionStatus());
        assertNotNull(item.getRefundCompletedAt());
    }

    @Test
    void paymentOrderRefundStillWorksAfterAuditionCancel() {
        setFee(1);
        UUID hq = user("hq-pay", "SUPER_ADMIN");
        UUID agency = user("agency-pay", "AGENCY");
        UUID applicant = user("app-pay", "APPLICANT");
        UUID audition = audition(agency);
        asSuper(hq);
        payments.addFx("KRW", new BigDecimal("1300"), "ACR_REFUND_IT", "HALF_UP", Instant.now().minusSeconds(120));
        UUID pkg = insertPackage("acr-pay", 2);
        asApplicant(applicant);
        Map<String, Object> created = payments.createOrder(applicant, pkg, "KR", "MOCK", "MOCK_CARD", "acr-pay-idem");
        String orderNo = (String) created.get("orderNo");
        long chargeMinor = ((Number) created.get("chargeAmountMinor")).longValue();
        payments.confirm(applicant, orderNo, "SUCCESS", chargeMinor, null);
        credits.grantCredits(applicant, 1, CreditGrantReason.ADMIN_GRANT, "apply-top-up", applicant, "it");
        submit.submitApplication(request(audition));
        asAgency(agency);
        cancelService.cancel(audition, "pay path");
        asApplicant(applicant);
        payments.refund(applicant, orderNo, chargeMinor, "acr-after-cancel", false);
        assertEquals("CANCELLED", payments.myOrder(applicant, orderNo).get("status"));
    }

    @Test
    void failedRefundRowRetrySucceeds() {
        setFee(2);
        UUID agency = user("agency-retry", "AGENCY");
        UUID applicant = user("app-retry", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(applicant);
        credits.grantCredits(applicant, 5, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        var app = submit.submitApplication(request(audition));
        UUID refundId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO application_refunds (
                    id, application_id, audition_id, initiated_by_user_id, status, payment_rail,
                    credit_paid_restored, credit_free_restored, point_amount_restored, failure_reason)
                VALUES (?, ?, ?, ?, 'FAILED', 'NONE', 0, 0, 0, 'simulated')
                """, refundId, app.getId(), audition, agency);
        asAgency(agency);
        long before = credits.getBalance(applicant);
        refundService.refundApplication(app.getId(), audition, agency, "retry");
        assertEquals(before + 2, credits.getBalance(applicant));
        assertEquals("SUCCEEDED", jdbc.queryForObject(
                "SELECT status FROM application_refunds WHERE id = ?", String.class, refundId));
    }

    @Test
    void paidRefundRestoreNearNowWhenExtensionDisabledByDefault() {
        setFee(3);
        UUID agency = user("agency-no-ext", "AGENCY");
        UUID applicant = user("app-no-ext", "APPLICANT");
        UUID audition = audition(agency);
        UUID packageId = insertPackage("acr-no-ext", 5);
        UUID paymentId = UUID.randomUUID();
        Instant paidAt = Instant.now();
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at
                ) VALUES (?, ?, ?, ?, 'TEST', 5, 'USD', 'PAID', 5, 0, ?)
                """, paymentId, "ACR-NOEXT-" + paymentId, applicant, packageId, Timestamp.from(paidAt));
        credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
        asApplicant(applicant);
        submit.submitApplication(request(audition));
        Instant beforeCancel = Instant.now();
        asAgency(agency);
        cancelService.cancel(audition, "no extension default");
        Instant afterCancel = Instant.now();
        Timestamp restoreAt = jdbc.queryForObject("""
                SELECT occurred_at FROM application_credit_refund_restores WHERE bucket = 'PAID' LIMIT 1
                """, Timestamp.class);
        assertNotNull(restoreAt);
        assertFalse(restoreAt.toInstant().isBefore(beforeCancel.minusSeconds(5)));
        assertFalse(restoreAt.toInstant().isAfter(afterCancel.plusSeconds(5)));
    }

    @Test
    void existingRefundRestoreTimestampNotRewrittenOnLaterCancel() {
        setFee(1);
        UUID agency = user("agency-grand", "AGENCY");
        UUID applicantA = user("app-grand-a", "APPLICANT");
        UUID applicantB = user("app-grand-b", "APPLICANT");
        UUID audition = audition(agency);
        Instant legacyRestore = Instant.parse("2030-06-01T00:00:00Z");
        asApplicant(applicantA);
        credits.grantCredits(applicantA, 2, CreditGrantReason.ADMIN_GRANT, "a", agency, "it");
        UUID appA = submit.submitApplication(request(audition)).getId();
        jdbc.update("""
                INSERT INTO application_refunds (
                    id, application_id, audition_id, initiated_by_user_id, status, payment_rail,
                    credit_paid_restored, credit_free_restored, point_amount_restored, completed_at, created_at, updated_at
                ) VALUES (?, ?, ?, ?, 'SUCCEEDED', 'CREDIT', 0, 1, 0, NOW(), NOW(), NOW())
                """, UUID.randomUUID(), appA, audition, agency);
        jdbc.update("""
                INSERT INTO application_credit_refund_restores (
                    id, application_id, usage_credit_transaction_id, bucket, credits, payment_order_id, cash_usd, occurred_at
                ) VALUES (?, ?, (SELECT id FROM credit_transactions WHERE user_id = ? AND type = 'USE' LIMIT 1),
                    'FREE', 1, NULL, NULL, ?)
                """, UUID.randomUUID(), appA, applicantA, Timestamp.from(legacyRestore));
        asApplicant(applicantB);
        credits.grantCredits(applicantB, 1, CreditGrantReason.ADMIN_GRANT, "b", agency, "it");
        submit.submitApplication(request(audition));
        asAgency(agency);
        cancelService.cancel(audition, "grandfather");
        Timestamp kept = jdbc.queryForObject(
                "SELECT occurred_at FROM application_credit_refund_restores WHERE application_id = ?",
                Timestamp.class, appA);
        assertEquals(legacyRestore, kept.toInstant());
    }

    @Test
    void paidLotRestoreOccurredAtHonorsExtensionDays() {
        int previous = refundProperties.getPaidLotExtensionDays();
        refundProperties.setPaidLotExtensionDays(365);
        try {
            setFee(3);
            UUID agency = user("agency-ext", "AGENCY");
            UUID applicant = user("app-ext", "APPLICANT");
            UUID audition = audition(agency);
            UUID packageId = insertPackage("acr-ext", 5);
            UUID paymentId = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO payment_orders (
                        id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at
                    ) VALUES (?, ?, ?, ?, 'TEST', 5, 'USD', 'PAID', 5, 0, ?)
                    """, paymentId, "ACR-EXT-" + paymentId, applicant, packageId, Timestamp.from(Instant.now()));
            credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
            asApplicant(applicant);
            submit.submitApplication(request(audition));
            Instant beforeCancel = Instant.now();
            asAgency(agency);
            cancelService.cancel(audition, "extension");
            Instant minAllowed = beforeCancel.plus(364, ChronoUnit.DAYS);
            Timestamp restoreAt = jdbc.queryForObject("""
                    SELECT occurred_at FROM application_credit_refund_restores WHERE bucket = 'PAID' LIMIT 1
                    """, Timestamp.class);
            assertNotNull(restoreAt);
            assertFalse(restoreAt.toInstant().isBefore(minAllowed));
        } finally {
            refundProperties.setPaidLotExtensionDays(previous);
        }
    }

    @Test
    void freeRefundRestoreStaysNearNowWhenPaidExtensionConfigured() {
        int previous = refundProperties.getPaidLotExtensionDays();
        refundProperties.setPaidLotExtensionDays(365);
        try {
            setFee(2);
            UUID agency = user("agency-free-ext", "AGENCY");
            UUID applicant = user("app-free-ext", "APPLICANT");
            UUID audition = audition(agency);
            asApplicant(applicant);
            credits.grantCredits(applicant, 2, CreditGrantReason.ADMIN_GRANT, "free", agency, "it");
            submit.submitApplication(request(audition));
            Instant beforeCancel = Instant.now();
            asAgency(agency);
            cancelService.cancel(audition, "free near now");
            Instant afterCancel = Instant.now();
            Timestamp freeRestore = jdbc.queryForObject("""
                    SELECT occurred_at FROM application_credit_refund_restores WHERE bucket = 'FREE' LIMIT 1
                    """, Timestamp.class);
            assertNotNull(freeRestore);
            assertFalse(freeRestore.toInstant().isBefore(beforeCancel.minusSeconds(5)));
            assertFalse(freeRestore.toInstant().isAfter(afterCancel.plusSeconds(5)));
        } finally {
            refundProperties.setPaidLotExtensionDays(previous);
        }
    }

    @Test
    void concurrentApplyAndCancelLeavesConsistentState() throws Exception {
        setFee(3);
        UUID agency = user("agency-race", "AGENCY");
        UUID applicantA = user("race-a", "APPLICANT");
        UUID applicantB = user("race-b", "APPLICANT");
        UUID audition = audition(agency);
        asApplicant(applicantA);
        credits.grantCredits(applicantA, 5, CreditGrantReason.ADMIN_GRANT, "a", null, "it");
        credits.grantCredits(applicantB, 5, CreditGrantReason.ADMIN_GRANT, "b", null, "it");
        submit.submitApplication(request(audition));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch cancelStarted = new CountDownLatch(1);
        Future<Integer> applyFuture = pool.submit(() -> {
            asApplicant(applicantB);
            for (int i = 0; i < 40; i++) {
                try {
                    submit.submitApplication(request(audition));
                    return 200;
                } catch (ResponseStatusException ex) {
                    if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                        return 400;
                    }
                }
                cancelStarted.await(500, TimeUnit.MILLISECONDS);
            }
            return 0;
        });
        Future<?> cancelFuture = pool.submit(() -> {
            Thread.sleep(30);
            asAgency(agency);
            cancelStarted.countDown();
            cancelService.cancel(audition, "race");
            return null;
        });
        pool.shutdown();
        assertTrue(pool.awaitTermination(45, TimeUnit.SECONDS));
        cancelFuture.get(10, TimeUnit.SECONDS);
        Integer applyCode = applyFuture.get(10, TimeUnit.SECONDS);
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM auditions WHERE id = ?", String.class, audition));
        int apps = jdbc.queryForObject("SELECT COUNT(*) FROM applications WHERE audition_id = ?", Integer.class, audition);
        assertTrue(apps >= 1 && apps <= 2);
        int refunds = jdbc.queryForObject(
                "SELECT COUNT(*) FROM application_refunds WHERE audition_id = ? AND status = 'SUCCEEDED'",
                Integer.class, audition);
        assertEquals(apps, refunds);
        assertTrue(applyCode == 200 || applyCode == 400, "apply code=" + applyCode);
    }

    private record OrgSetup(UUID branchId, UUID contractId) {}

    private OrgSetup bootstrapSettlementOrg(UUID hq, UUID owner) {
        asSuper(hq);
        countries.createCountry(COUNTRY, "AC Refund Home", "USD");
        AgencyRow agency = crm.register(new AgencyDraft(
                COUNTRY, "AC Agency", "AC Legal", "BR-AC", "C", "c@acr.test", "0", "https://example.com", null, owner, "n"));
        crm.decide(agency.id(), AgencyApproval.SUBMIT, "접수", null);
        crm.decide(agency.id(), AgencyApproval.RECOMMEND, "요청", null);
        crm.decide(agency.id(), AgencyApproval.HQ_APPROVE, "승인", owner);
        ContractView contract = contracts.create(moneyContract(agency.id(), hq, "AC-REF"));
        return new OrgSetup(agency.id(), contract.id());
    }

    private Draft moneyContract(UUID agencyId, UUID rep, String number) {
        return new Draft(
                number + "-" + UUID.randomUUID(), COUNTRY, agencyId, "Counterparty", rep, "Entity",
                LocalDate.parse("2026-10-01"), null, 2000, SettlementMath.BASIS_PAID_USAGE,
                SettlementMath.ROUNDING_HALF_UP, "USD", 0L, 0L, "acr cancel IT",
                SettlementMath.REFUND_DEDUCT, SettlementMath.DEDUCTION_FIXED, SettlementMath.DEDUCTION_FIXED);
    }

    private void placeAuditionApplyUseInOctober(UUID applicantId) {
        int updated = jdbc.update("""
                UPDATE credit_transactions
                SET created_at = ?
                WHERE user_id = ? AND type = 'USE' AND reason = 'AUDITION_APPLY'
                """, Timestamp.from(OCTOBER_APPLY_USE_AT), applicantId);
        assertEquals(1, updated);
    }

    private void placeFreeGrantBeforeOctoberUse(UUID applicantId) {
        int updated = jdbc.update("""
                UPDATE credit_transactions
                SET created_at = ?
                WHERE user_id = ? AND type = 'GRANT'
                """, Timestamp.from(OCTOBER_FREE_GRANT_AT), applicantId);
        assertEquals(1, updated);
    }

    private void restorePointSettings() {
        if (originalPointSettings == null) {
            return;
        }
        jdbc.queryForList("SELECT id FROM users WHERE email LIKE '%@acr.test' AND role = 'SUPER_ADMIN' LIMIT 1", UUID.class)
                .stream()
                .findFirst()
                .ifPresent(admin -> {
                    asSuper(admin);
                    pointPolicies.updateSettings(originalPointSettings);
                });
    }

    private void setFee(long usd) {
        jdbc.update("UPDATE platform_application_fee SET amount_usd = ? WHERE id = 1", usd);
    }

    private static CreateApplicationRequest request(UUID auditionId) {
        CreateApplicationRequest body = new CreateApplicationRequest();
        body.setAuditionId(auditionId);
        body.setName("AC Applicant");
        body.setBirthDate("2000-01-01");
        body.setNationality("KR");
        body.setVideoUrl(VIDEO_URL);
        return body;
    }

    private UUID insertPackage(String name, long creditsAmount) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO credit_packages (id, name, price, credits, bonus_credits) VALUES (?, ?, ?, ?, 0)",
                id, name, creditsAmount, creditsAmount);
        return id;
    }

    private UUID user(String handle, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', ?, ?, ?, ?, ?, '1990-01-01')
                """, id, handle + "@acr.test", role, handle, handle, handle, COUNTRY);
        return id;
    }

    private UUID audition(UUID owner) {
        return audition(owner, null);
    }

    private UUID audition(UUID owner, UUID branchId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO auditions (id, owner_id, title, description, status, country_code, posting_branch_id, group_id, process_mode, agency_name)
                VALUES (?, ?, 'acr', '', 'OPEN', ?, ?, ?, 'SINGLE', 'acr-agency')
                """, id, owner, COUNTRY, branchId, UUID.randomUUID());
        return id;
    }

    private static void asApplicant(UUID id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, "n/a", List.of(new SimpleGrantedAuthority("ROLE_APPLICANT"), new SimpleGrantedAuthority("ROLE_USER"))));
    }

    private static void asAgency(UUID id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, "n/a", List.of(new SimpleGrantedAuthority("ROLE_AGENCY"), new SimpleGrantedAuthority("ROLE_USER"))));
    }

    private static void asSuper(UUID id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, "n/a", List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"))));
    }
}