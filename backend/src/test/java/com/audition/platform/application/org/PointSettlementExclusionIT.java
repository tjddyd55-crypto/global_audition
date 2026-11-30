package com.audition.platform.application.org;

import com.audition.platform.api.dto.CreateApplicationRequest;
import com.audition.platform.application.applications.ApplicationSubmitService;
import com.audition.platform.application.credit.CreditGrantReason;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.org.ContractService.ContractView;
import com.audition.platform.application.org.ContractService.Draft;
import com.audition.platform.application.org.CrmService.AgencyDraft;
import com.audition.platform.application.org.JdbcCrmStore.AgencyRow;
import com.audition.platform.application.org.SettlementService.SettlementView;
import com.audition.platform.application.points.PointPolicies;
import com.audition.platform.application.points.PointPolicies.Settings;
import com.audition.platform.application.points.PointsService;
import com.audition.platform.application.points.PointWallet;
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

/**
 * 자동화된 정산·대시보드 로직 검증(실결제·PG 검증 아님).
 * Testcontainers 대신 로컬 Postgres {@link com.audition.platform.infra.TestDatabase} 패턴.
 * <p>지원 취소→포인트/크레딧 환급: 현재 프로덕션에 해당 API·서비스 경로가 없어
 * (AUDITION_APPLY USE 역분개·{@code point_entries.REFUND} 미사용) cancel 케이스 IT는 포함하지 않는다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
})
class PointSettlementExclusionIT {

    private static final String COUNTRY = "PX";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationSubmitService applications;
    @Autowired private CreditService credits;
    @Autowired private PaymentOrderRepository paymentOrders;
    @Autowired private CountryOrgService countries;
    @Autowired private CrmService crm;
    @Autowired private ContractService contracts;
    @Autowired private AttributionService attributions;
    @Autowired private SettlementService settlements;
    @Autowired private CountryWorkspaceService workspace;
    @Autowired private PointPolicies pointPolicies;
    @Autowired private PointsService points;
    @Autowired private PointWallet wallets;
    private Settings originalPointSettings;
    private long originalFee;

    @BeforeEach
    void remember() {
        originalPointSettings = pointPolicies.settings();
        originalFee = jdbc.queryForObject("SELECT amount_usd FROM platform_application_fee WHERE id = 1", Long.class);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE platform_application_fee SET amount_usd = ? WHERE id = 1", originalFee);
        if (originalPointSettings != null) {
            try {
                jdbc.queryForList("SELECT id FROM users WHERE email LIKE '%@qa.px.test' AND role = 'SUPER_ADMIN' LIMIT 1", java.util.UUID.class)
                        .stream()
                        .findFirst()
                        .ifPresent(admin -> {
                            asSuper(admin);
                            pointPolicies.updateSettings(originalPointSettings);
                        });
            } catch (RuntimeException ignored) {
                // 롤백 생략
            }
        }
        jdbc.update("DELETE FROM payout_fx_audit WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM payout_fx_records WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM settlement_adjustments WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM settlement_lines WHERE settlement_id IN (SELECT id FROM monthly_settlements WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM monthly_settlements WHERE country_code = ?", COUNTRY);
        jdbc.update("""
                DELETE FROM revenue_attributions
                WHERE trim(attributed_country) = ?
                   OR credit_transaction_id IN (SELECT id FROM credit_transactions WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test'))
                   OR payment_order_id IN (SELECT id FROM payment_orders WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test'))
                   OR application_id IN (SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test'))
                """, COUNTRY);
        jdbc.update("DELETE FROM point_entries WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test')");
        jdbc.update("DELETE FROM application_sns_links WHERE application_id IN (SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test'))");
        jdbc.update("DELETE FROM application_videos WHERE application_id IN (SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test'))");
        jdbc.update("DELETE FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test')");
        jdbc.update("DELETE FROM auditions WHERE owner_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test') OR posting_branch_id IN (SELECT id FROM crm_agencies WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM contract_documents WHERE contract_id IN (SELECT id FROM contracts WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM contract_versions WHERE contract_id IN (SELECT id FROM contracts WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM contracts WHERE country_code = ?", COUNTRY);
        jdbc.update("DELETE FROM crm_activities WHERE country_code = ?", COUNTRY);
        jdbc.update("DELETE FROM crm_approval_events WHERE crm_agency_id IN (SELECT id FROM crm_agencies WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM crm_stage_events WHERE crm_agency_id IN (SELECT id FROM crm_agencies WHERE country_code = ?)", COUNTRY);
        jdbc.update("DELETE FROM crm_agencies WHERE country_code = ?", COUNTRY);
        jdbc.update("DELETE FROM credit_lot_allocations WHERE usage_credit_transaction_id IN (SELECT id FROM credit_transactions WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test'))");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test')");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test')");
        jdbc.update("DELETE FROM credit_packages WHERE name LIKE 'qa-px-%'");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@qa.px.test')");
        jdbc.update("DELETE FROM users WHERE email LIKE '%@qa.px.test'");
        jdbc.update("DELETE FROM countries WHERE code = ?", COUNTRY);
    }

    @Test
    void pointApplyExcludedFromSettlementPaidCreditsIncludedDashboardMatches() {
        setFee(3);
        UUID hq = insertUser("SUPER_ADMIN");
        UUID owner = insertUser("AGENCY");
        UUID pointApplicant = insertUser("APPLICANT");
        UUID paidApplicant = insertUser("APPLICANT");
        asSuper(hq);
        countries.createCountry(COUNTRY, "Point Settlement Home", "USD");
        AgencyRow agency = crm.register(new AgencyDraft(
                COUNTRY, "Point Agency", "Legal", "BR-PX", "C", "c@example.com", "0", "https://example.com", null, owner, "n"));
        crm.decide(agency.id(), AgencyApproval.SUBMIT, "접수", null);
        crm.decide(agency.id(), AgencyApproval.RECOMMEND, "요청", null);
        crm.decide(agency.id(), AgencyApproval.HQ_APPROVE, "승인", owner);
        ContractView contract = contracts.create(moneyContract(agency.id(), hq, "QA-PX"));
        pointPolicies.updateSettings(new Settings(true, false, true, true, 300));
        points.adjust(new PointsService.Adjustment(pointApplicant, UUID.randomUUID(), 300, "IT seed", null));
        UUID packageId = insertPackage("qa-px-paid", 5);
        UUID paymentId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at
                ) VALUES (?, ?, ?, ?, 'TEST', 5, 'USD', 'PAID', 5, 0, ?)
                """, paymentId, "QA-PX-" + paymentId, paidApplicant, packageId,
                Timestamp.from(OffsetDateTime.parse("2026-10-04T00:00:00Z").toInstant()));
        credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
        UUID audition = insertAudition(owner, agency.id());
        asApplicant(pointApplicant);
        var pointApp = applications.submitApplication(pointRequest(audition, 300));
        assertEquals(0, wallets.read(pointApplicant).balance());
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM revenue_attributions WHERE application_id = ?", Integer.class, pointApp.getId()));
        asApplicant(paidApplicant);
        applications.submitApplication(creditRequest(audition));
        shiftOctoberUses(pointApplicant, paidApplicant);
        asSuper(hq);
        attributions.reconcileApplyUses();
        SettlementView settlement = settlements.calculate(COUNTRY, contract.id(), "2026-10");
        assertEquals(3L, settlement.targetRevenueUsd(), "유료 크레딧 1건(수수료 USD 3); 포인트 지원만 정산 제외");
        assertEquals(
                1,
                jdbc.queryForObject(
                        "SELECT COUNT(*) FROM revenue_attributions WHERE attributed_country = ? AND recognition = 'SALES'",
                        Integer.class,
                        COUNTRY));
        CountryWorkspaceService.Metrics metrics = workspace.metrics(COUNTRY, "2026-10");
        assertEquals(settlement.targetRevenueUsd(), metrics.feePerformanceUsd());
        assertEquals(metrics.settlementBaseUsd(), metrics.feePerformanceUsd());
        assertEquals(0L, metrics.freeUsageCredits());
        assertEquals(3L, metrics.paidUsageCredits(), "유료 크레딧 지원 1건(수수료 3
크레딧)");
    }

    private void shiftOctoberUses(UUID pointUser, UUID paidUser) {
        Instant at = OffsetDateTime.parse("2026-10-16T12:00:00Z").toInstant();
        jdbc.update("""
                UPDATE credit_transactions SET created_at = ?
                WHERE user_id = ? AND type = 'USE' AND reason = 'AUDITION_APPLY'
                """, Timestamp.from(at), paidUser);
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions WHERE user_id = ? AND type = 'USE' AND reason = 'AUDITION_APPLY'",
                Integer.class, pointUser));
    }

    private static CreateApplicationRequest pointRequest(UUID audition, long cost) {
        CreateApplicationRequest body = creditRequest(audition);
        body.setPaymentMethod("POINT");
        body.setExpectedPointCost(cost);
        return body;
    }

    private static CreateApplicationRequest creditRequest(UUID audition) {
        CreateApplicationRequest body = new CreateApplicationRequest();
        body.setAuditionId(audition);
        body.setName("QA Applicant");
        body.setBirthDate("2000-01-01");
        body.setNationality("KR");
        body.setVideoUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        return body;
    }

    private Draft moneyContract(UUID agencyId, UUID rep, String number) {
        return new Draft(
                number + "-" + UUID.randomUUID(), COUNTRY, agencyId, "Counterparty", rep, "Entity",
                LocalDate.parse("2026-10-01"), null, 2000, SettlementMath.BASIS_PAID_USAGE,
                SettlementMath.ROUNDING_HALF_UP, "USD", 0L, 0L, "point settlement IT",
                SettlementMath.REFUND_DEDUCT, SettlementMath.DEDUCTION_FIXED, SettlementMath.DEDUCTION_FIXED);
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
                INSERT INTO auditions (id, owner_id, title, description, status, country_code, posting_branch_id, group_id, process_mode)
                VALUES (?, ?, 'qa point', 'desc', 'OPEN', 'PH', ?, ?, 'SINGLE')
                """, id, ownerId, branchId, id);
        return id;
    }

    private UUID insertUser(String role) {
        UUID id = UUID.randomUUID();
        String handle = "px" + id.toString().replace("-", "").substring(0, 10);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', ?, ?, ?, ?, 'PH', '2000-01-01')
                """, id, handle + "@qa.px.test", role, handle, handle, handle);
        return id;
    }

    private static void asApplicant(UUID id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, null, List.of(new SimpleGrantedAuthority("ROLE_APPLICANT"), new SimpleGrantedAuthority("ROLE_USER"))));
    }

    private static void asSuper(UUID id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, null, List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"))));
    }
}