package com.audition.platform.application.audition.cancel;

import com.audition.platform.api.dto.CreateApplicationRequest;
import com.audition.platform.application.applications.ApplicationSubmitService;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.org.*;
import com.audition.platform.application.org.ContractService.ContractView;
import com.audition.platform.application.org.ContractService.Draft;
import com.audition.platform.application.org.CrmService.AgencyDraft;
import com.audition.platform.application.org.JdbcCrmStore.AgencyRow;
import com.audition.platform.application.org.SettlementService.SettlementView;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
})
class AuditionCancelRefundSettlementIT {

    private static final String COUNTRY = "AC";
    private static final String VIDEO_URL = "https://www.youtube.com/watch?v=dQw4w9WgXcQ";
    private static final Instant OCTOBER_APPLY_USE_AT =
            OffsetDateTime.parse("2026-10-16T12:00:00Z").toInstant();

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationSubmitService applications;
    @Autowired private CreditService credits;
    @Autowired private AuditionCancelService cancelService;
    @Autowired private PaymentOrderRepository paymentOrders;
    @Autowired private CountryOrgService countries;
    @Autowired private CrmService crm;
    @Autowired private ContractService contracts;
    @Autowired private AttributionService attributions;
    @Autowired private SettlementService settlements;
    @Autowired private CountryWorkspaceService workspace;
    @Autowired private JdbcCreditLotStore lots;

    private long originalFee;

    @BeforeEach
    void rememberFee() {
        originalFee = jdbc.queryForObject("SELECT amount_usd FROM platform_application_fee WHERE id = 1", Long.class);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE platform_application_fee SET amount_usd = ? WHERE id = 1", originalFee);
        jdbc.update("DELETE FROM audition_cancel_settlement_adjustments WHERE application_refund_id IN "
                + "(SELECT id FROM application_refunds WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')))");
        jdbc.update("DELETE FROM application_credit_refund_restores WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM application_refunds WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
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
        jdbc.update("DELETE FROM credit_packages WHERE name LIKE 'acr-set-%'");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM users WHERE email LIKE '%@acr.test'");
        jdbc.update("DELETE FROM countries WHERE code = ?", COUNTRY);
        lots.rebuild();
    }

    @Test
    void beforeSettlementFreezeCancelWritesSalesRefundAttributionOnly() {
        setFee(3);
        PaidApplyContext ctx = paidApplyWithAttribution();
        String compensationBefore = jdbc.queryForObject("""
                SELECT compensation_final FROM monthly_settlements
                WHERE country_code = ? AND contract_id = ? AND period_key = '2026-10'
                """, String.class, COUNTRY, ctx.contractId());
        asAgency(ctx.owner());
        cancelService.cancel(ctx.audition(), "before freeze");
        assertEquals(1, countRefundAttributions(ctx.audition()));
        assertEquals(0, countAdjustmentsForSettlement(ctx.settlementId()));
        String compensationAfter = jdbc.queryForObject("""
                SELECT compensation_final FROM monthly_settlements
                WHERE id = ?
                """, String.class, ctx.settlementId());
        assertEquals(compensationBefore, compensationAfter);
    }

    @Test
    void afterApprovedSettlementFreezeCancelWritesAdjustmentAndPreservesCompensation() {
        setFee(3);
        PaidApplyContext ctx = paidApplyWithAttribution();
        settlements.submitReview(ctx.settlementId());
        settlements.approve(ctx.settlementId());
        String frozenCompensation = jdbc.queryForObject(
                "SELECT compensation_final FROM monthly_settlements WHERE id = ?", String.class, ctx.settlementId());
        assertEquals("APPROVED", jdbc.queryForObject(
                "SELECT status FROM monthly_settlements WHERE id = ?", String.class, ctx.settlementId()));
        asAgency(ctx.owner());
        cancelService.cancel(ctx.audition(), "after approve");
        assertEquals(1, countRefundAttributions(ctx.audition()));
        assertEquals(1, countAdjustmentsForSettlement(ctx.settlementId()));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM audition_cancel_settlement_adjustments WHERE settlement_id = ?",
                Integer.class, ctx.settlementId()));
        String stillFrozen = jdbc.queryForObject(
                "SELECT compensation_final FROM monthly_settlements WHERE id = ?", String.class, ctx.settlementId());
        assertEquals(frozenCompensation, stillFrozen);
    }

    @Test
    void dashboardFeePerformanceMatchesSettlementAfterCancel() {
        setFee(3);
        PaidApplyContext ctx = paidApplyWithAttribution();
        SettlementView before = settlements.calculate(COUNTRY, ctx.contractId(), "2026-10");
        settlements.submitReview(ctx.settlementId());
        settlements.approve(ctx.settlementId());
        asAgency(ctx.owner());
        cancelService.cancel(ctx.audition(), "dashboard");
        asSuper(ctx.hq());
        SettlementView frozen = settlements.calculate(COUNTRY, ctx.contractId(), "2026-10");
        CountryWorkspaceService.Metrics metrics = workspace.metrics(COUNTRY, "2026-10");
        assertEquals(frozen.targetRevenueUsd(), metrics.feePerformanceUsd());
        assertEquals(before.targetRevenueUsd(), frozen.targetRevenueUsd());
        assertNotNull(metrics.feePerformanceUsd());
    }

    private PaidApplyContext paidApplyWithAttribution() {
        UUID hq = insertUser("SUPER_ADMIN");
        UUID owner = insertUser("AGENCY");
        UUID applicant = insertUser("APPLICANT");
        asSuper(hq);
        countries.createCountry(COUNTRY, "AC Settlement", "USD");
        AgencyRow agency = crm.register(new AgencyDraft(
                COUNTRY, "AC Settle", "Legal", "BR-SET", "C", "c@acr.test", "0", "https://example.com", null, owner, "n"));
        crm.decide(agency.id(), AgencyApproval.SUBMIT, "접수", null);
        crm.decide(agency.id(), AgencyApproval.RECOMMEND, "요청", null);
        crm.decide(agency.id(), AgencyApproval.HQ_APPROVE, "승인", owner);
        ContractView contract = contracts.create(moneyContract(agency.id(), hq, "AC-STL"));
        UUID packageId = insertPackage("acr-set-paid", 5);
        UUID paymentId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at
                ) VALUES (?, ?, ?, ?, 'TEST', 5, 'USD', 'PAID', 5, 0, ?)
                """, paymentId, "ACR-SET-" + paymentId, applicant, packageId,
                Timestamp.from(OffsetDateTime.parse("2026-10-03T00:00:00Z").toInstant()));
        credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
        UUID audition = insertAudition(owner, agency.id());
        asApplicant(applicant);
        applications.submitApplication(request(audition));
        placeAuditionApplyUseInOctober(applicant);
        asSuper(hq);
        attributions.reconcileApplyUses();
        SettlementView stored = settlements.calculate(COUNTRY, contract.id(), "2026-10");
        return new PaidApplyContext(hq, owner, audition, contract.id(), stored.id());
    }

    private int countRefundAttributions(UUID auditionId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM revenue_attributions
                WHERE audition_id = ? AND recognition = 'SALES' AND line_kind = 'REFUND'
                """, Integer.class, auditionId);
        return count == null ? 0 : count;
    }

    private int countAdjustmentsForSettlement(UUID settlementId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM settlement_adjustments WHERE settlement_id = ?", Integer.class, settlementId);
        return count == null ? 0 : count;
    }

    private record PaidApplyContext(UUID hq, UUID owner, UUID audition, UUID contractId, UUID settlementId) {}

    private void placeAuditionApplyUseInOctober(UUID applicantId) {
        int updated = jdbc.update("""
                UPDATE credit_transactions
                SET created_at = ?
                WHERE user_id = ? AND type = 'USE' AND reason = 'AUDITION_APPLY'
                """, Timestamp.from(OCTOBER_APPLY_USE_AT), applicantId);
        assertEquals(1, updated);
    }

    private Draft moneyContract(UUID agencyId, UUID rep, String number) {
        return new Draft(
                number + "-" + UUID.randomUUID(), COUNTRY, agencyId, "Counterparty", rep, "Entity",
                LocalDate.parse("2026-10-01"), null, 2000, SettlementMath.BASIS_PAID_USAGE,
                SettlementMath.ROUNDING_HALF_UP, "USD", 0L, 0L, "acr settlement IT",
                SettlementMath.REFUND_DEDUCT, SettlementMath.DEDUCTION_FIXED, SettlementMath.DEDUCTION_FIXED);
    }

    private static CreateApplicationRequest request(UUID auditionId) {
        CreateApplicationRequest body = new CreateApplicationRequest();
        body.setAuditionId(auditionId);
        body.setName("AC Settlement Applicant");
        body.setBirthDate("2000-01-01");
        body.setNationality("KR");
        body.setVideoUrl(VIDEO_URL);
        return body;
    }

    private void setFee(long usd) {
        jdbc.update("UPDATE platform_application_fee SET amount_usd = ? WHERE id = 1", usd);
    }

    private UUID insertPackage(String name, long creditsAmount) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO credit_packages (id, name, price, credits, bonus_credits) VALUES (?, ?, ?, ?, 0)",
                id, name, creditsAmount, creditsAmount);
        return id;
    }

    private UUID insertAudition(UUID ownerId, UUID branchId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO auditions (id, owner_id, title, description, status, country_code, posting_branch_id, group_id, process_mode, agency_name)
                VALUES (?, ?, 'acr-settle', 'desc', 'OPEN', ?, ?, ?, 'SINGLE', 'acr')
                """, id, ownerId, COUNTRY, branchId, id);
        return id;
    }

    private UUID insertUser(String role) {
        UUID id = UUID.randomUUID();
        String handle = "s" + id.toString().replace("-", "").substring(0, 10);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', ?, ?, ?, ?, ?, '1990-01-01')
                """, id, handle + "@acr.test", role, handle, handle, handle, COUNTRY);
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