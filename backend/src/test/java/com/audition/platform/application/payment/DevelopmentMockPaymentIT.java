package com.audition.platform.application.payment;

import com.audition.platform.application.credit.CreditService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * P0-B (지시문 2.3 #12): Railway Development + APP_PAYMENT_MOCK_ALLOWED=true 에서는
 * MOCK 주문 → 승인 → 크레딧 지급이 그대로 동작한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "RAILWAY_ENVIRONMENT_NAME=development",
        "app.runtime-environment=",
        "app.payment.mock.allowed=true",
})
class DevelopmentMockPaymentIT {

    private static final String DOMAIN = "@dev.mock.flow.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private PaymentService payments;
    @Autowired private CreditService credits;
    @Autowired private PaymentEnvironmentGuard guard;

    private UUID pkg;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM payment_error_logs WHERE order_no IN (SELECT order_no FROM payment_orders WHERE user_id IN (" + users + "))");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        if (pkg != null) {
            jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
        }
    }

    @Test
    void developmentMockOrderConfirmsAndGrantsCreditsOnce() {
        assertFalse(guard.production());
        assertTrue(guard.mockAllowed());

        as(JapanPaymentFixture.hq(jdbc), "SUPER_ADMIN");
        assertEquals("CONNECTED", payments.testConnection("MOCK").get("result"));
        assertTrue(payments.providerViews().stream().anyMatch(row -> "MOCK".equals(row.get("id"))));

        UUID applicant = user();
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
        pkg = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'dev-mock-flow', 2, 2, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
        as(applicant, "APPLICANT");
        assertTrue(payments.availableMethods("US").stream().anyMatch(row -> "MOCK".equals(row.get("providerId"))));
        Map<String, Object> order = payments.createOrder(applicant, pkg, "US", "MOCK", "MOCK_CARD", "dev-mock-1");
        String orderNo = (String) order.get("orderNo");
        long minor = ((Number) order.get("chargeAmountMinor")).longValue();
        assertEquals("PAID", payments.confirm(applicant, orderNo, "SUCCESS", minor, null).get("status"));
        payments.confirm(applicant, orderNo, "SUCCESS", minor, null);
        assertEquals(2L, credits.getBalance(applicant));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions WHERE user_id = ? AND reference_id = ?", Integer.class, applicant, orderNo));
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String handle = "dmf" + id.toString().replace("-", "").substring(0, 8);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'US', '1995-05-05')
                """, id, handle + DOMAIN, handle, handle, handle);
        return id;
    }

    private static void as(UUID id, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
