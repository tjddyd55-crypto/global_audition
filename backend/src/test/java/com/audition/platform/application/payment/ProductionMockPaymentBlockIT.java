package com.audition.platform.application.payment;

import com.audition.platform.application.credit.CreditService;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import com.audition.platform.domain.payment.PaymentOrderStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * P0-B (지시문 2.3 #6~#8, #10, #11): Railway Production 을 재현한 컨텍스트에서 MOCK 결제가
 * 주문·승인·웹훅·콜백·관리자 테스트·크레딧 지급 어디에서도 성립하지 않는지 확인한다.
 * APP_PAYMENT_MOCK_ALLOWED=true 를 잘못 넣은 운영 설정도 함께 재현한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.translation.queue.global-daily-billed-characters=80000",
        "app.translation.queue.global-monthly-billed-characters=2500000",
        "app.r2.private-access-key=prod-private-ak",
        "app.r2.private-secret-key=prod-private-sk",
        "app.r2.bucket=prod-public-test",
        "app.r2.private-bucket=prod-private-test",
        "RAILWAY_ENVIRONMENT_NAME=production",
        "app.payment.mock.allowed=true",
})
class ProductionMockPaymentBlockIT {

    private static final String DOMAIN = "@prod.mock.block.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private PaymentService payments;
    @Autowired private PaymentOrderService legacyOrders;
    @Autowired private PaymentOrderRepository orders;
    @Autowired private CreditService credits;
    @Autowired private PaymentEnvironmentGuard guard;

    private UUID applicant;
    private UUID hq;
    private UUID pkg;
    private Map<String, Object> mockProvider;

    @BeforeEach
    void setUp() {
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
        mockProvider = jdbc.queryForMap("SELECT environment, enabled, contract_status, connection_status FROM payment_provider_configs WHERE id = 'MOCK'");
        hq = JapanPaymentFixture.hq(jdbc);
        applicant = user();
        pkg = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'prod-mock-block', 1, 1, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE payment_provider_configs SET environment = ?, enabled = ?, contract_status = ?, connection_status = ? WHERE id = 'MOCK'",
                mockProvider.get("environment"), mockProvider.get("enabled"), mockProvider.get("contract_status"), mockProvider.get("connection_status"));
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM payment_webhook_logs WHERE order_no IN (SELECT order_no FROM payment_orders WHERE user_id IN (" + users + "))");
        jdbc.update("DELETE FROM payment_error_logs WHERE order_no IN (SELECT order_no FROM payment_orders WHERE user_id IN (" + users + "))");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
    }

    @Test
    void guardTreatsThisContextAsProduction() {
        assertTrue(guard.production());
        assertFalse(guard.mockAllowed(), "#10 APP_PAYMENT_MOCK_ALLOWED=true must be ignored in production");
    }

    /** #6: 주문 생성 거부, MOCK 은 결제수단 목록에도 없다. */
    @Test
    void mockOrderCannotBeCreated() {
        as(applicant, "APPLICANT");
        assertTrue(payments.availableMethods("KR").stream().noneMatch(row -> "MOCK".equals(row.get("providerId"))));
        rejected(() -> payments.createOrder(applicant, pkg, "KR", "MOCK", "MOCK_CARD", "prod-mock-1"));
        rejected(() -> legacyOrders.preparePayment(applicant, pkg, "MOCK"));
        rejected(() -> legacyOrders.preparePayment(applicant, pkg, null));
        assertEquals(0, orderCount());
    }

    /** #7: 이미 존재하는 MOCK 주문도 승인·웹훅·콜백·관리자 테스트·크레딧 지급 모두 거부, 잔액·원장 불변. */
    @Test
    void everyMockSettlementPathIsRefusedAndLedgerStaysUntouched() {
        PaymentOrder ready = mockOrder(PaymentOrderStatus.READY);
        as(applicant, "APPLICANT");
        assertForbidden(() -> payments.confirm(applicant, ready.getOrderNo(), "SUCCESS", ready.getChargeAmountMinor(), null));
        assertForbidden(() -> legacyOrders.handleSuccessCallback(ready.getOrderNo(), "tx", null, applicant));
        String body = "{\"eventId\":\"evt-" + UUID.randomUUID() + "\",\"orderNo\":\"" + ready.getOrderNo() + "\",\"type\":\"PAYMENT_SUCCESS\"}";
        assertForbidden(() -> payments.receiveWebhook("MOCK", body,
                com.audition.platform.application.payment.gateway.GatewayTypes.WebhookDelivery.legacy("any-signature")));

        as(hq, "SUPER_ADMIN");
        assertForbidden(() -> payments.runAdminMockTest(applicantEmail(), pkg, "KR", "SUCCESS"));
        assertEquals("MOCK_DISABLED", payments.testConnection("MOCK").get("result"));
        assertTrue(payments.providerViews().stream().noneMatch(row -> "MOCK".equals(row.get("id"))));

        PaymentOrder paid = mockOrder(PaymentOrderStatus.PAID);
        assertForbidden(() -> credits.applyChargeFromPaymentOrder(paid));

        assertEquals(PaymentOrderStatus.READY, orders.findByOrderNo(ready.getOrderNo()).orElseThrow().getStatus());
        assertEquals(0L, credits.getBalance(applicant));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM credit_transactions WHERE user_id = ?", Integer.class, applicant));
    }

    /** #8: 관리자가 운영에서 MOCK 을 켜거나 environment 를 바꿀 수 없다. */
    @Test
    void administratorCannotEnableOrReclassifyMock() {
        as(hq, "SUPER_ADMIN");
        assertForbidden(() -> payments.updateProvider("MOCK", null, null, true));
        ResponseStatusException locked = assertThrows(ResponseStatusException.class,
                () -> payments.updateProvider("MOCK", "TEST", null, null));
        assertEquals("MOCK_ENVIRONMENT_LOCKED", locked.getReason());
        ResponseStatusException reserved = assertThrows(ResponseStatusException.class,
                () -> payments.updateProvider("PAYPAL", "MOCK", null, null));
        assertEquals("MOCK_ENVIRONMENT_RESERVED", reserved.getReason());
        assertEquals(mockProvider.get("environment"),
                jdbc.queryForObject("SELECT environment FROM payment_provider_configs WHERE id = 'MOCK'", String.class));
    }

    /** #11: DB 에서 MOCK 공급자 environment 가 TEST 로 바뀌어 있어도(과거 우회 경로) 어댑터 기준으로 차단. */
    @Test
    void testEnvironmentOnMockProviderDoesNotBypassTheGuard() {
        jdbc.update("UPDATE payment_provider_configs SET environment = 'TEST', enabled = TRUE, contract_status = 'TEST_READY', connection_status = 'CONNECTED' WHERE id = 'MOCK'");
        as(applicant, "APPLICANT");
        assertTrue(payments.availableMethods("KR").stream().noneMatch(row -> "MOCK".equals(row.get("providerId"))));
        rejected(() -> payments.createOrder(applicant, pkg, "KR", "MOCK", "MOCK_CARD", "prod-mock-bypass"));

        PaymentOrder ready = mockOrder(PaymentOrderStatus.READY);
        jdbc.update("UPDATE payment_orders SET environment = 'TEST' WHERE order_no = ?", ready.getOrderNo());
        assertForbidden(() -> payments.confirm(applicant, ready.getOrderNo(), "SUCCESS", ready.getChargeAmountMinor(), null));
        String body = "{\"eventId\":\"evt-" + UUID.randomUUID() + "\",\"orderNo\":\"" + ready.getOrderNo() + "\",\"type\":\"PAYMENT_SUCCESS\"}";
        assertForbidden(() -> payments.receiveWebhook("MOCK", body,
                com.audition.platform.application.payment.gateway.GatewayTypes.WebhookDelivery.legacy("any-signature")));
        assertEquals(0L, credits.getBalance(applicant));
    }

    private PaymentOrder mockOrder(PaymentOrderStatus status) {
        PaymentOrder order = new PaymentOrder();
        Instant now = Instant.now();
        order.setOrderNo("ORD-" + UUID.randomUUID().toString().replace("-", ""));
        order.setUserId(applicant);
        order.setPackageId(pkg);
        order.setProvider("MOCK");
        order.setProviderConfigId("MOCK");
        order.setMethodCode("MOCK_CARD");
        order.setAmount(BigDecimal.ONE);
        order.setCurrency("USD");
        order.setStatus(status);
        order.setCredits(1);
        order.setBonusCredits(0);
        order.setCreditsIssued(1L);
        order.setEnvironment("MOCK");
        order.setPaymentCountry("KR");
        order.setChargeCurrency("USD");
        order.setChargeAmountMinor(100L);
        order.setFxRate(BigDecimal.ONE);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        if (status == PaymentOrderStatus.PAID) {
            order.setPaidAt(now);
        }
        return orders.save(order);
    }

    private int orderCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM payment_orders WHERE user_id = ?", Integer.class, applicant);
    }

    private String applicantEmail() {
        return jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, applicant);
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String handle = "pmb" + id.toString().replace("-", "").substring(0, 8);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'KR')
                """, id, handle + DOMAIN, handle, handle, handle);
        return id;
    }

    private static void as(UUID id, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private static void assertForbidden(Executable call) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, call);
        assertEquals(403, ex.getStatusCode().value());
        assertEquals(MockPaymentDisabledException.CODE, ex.getReason());
    }

    /** 결제수단 단계에서 걸리면 400 PAYMENT_METHOD_UNAVAILABLE, 그 뒤 단계면 403 MOCK_DISABLED. 어느 쪽이든 거부. */
    private static void rejected(Executable call) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, call);
        int status = ex.getStatusCode().value();
        assertTrue(status == 400 || status == 403, "unexpected status " + status);
    }
}
