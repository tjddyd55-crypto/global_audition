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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "RAILWAY_ENVIRONMENT_NAME=development",
        "app.payment.mock.allowed=true",
        "app.payment.customer-payment-link.enabled=true",
})
class CustomerPaymentLinkFlowIT {

    private static final String DOMAIN = "@cpl.flow.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CustomerPaymentLinkService links;
    @Autowired private CustomerPaymentLinkFeature feature;
    @Autowired private CreditService credits;
    @Autowired private PaymentService payments;

    private UUID pkg;
    private String urlToken;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE platform_payment_settings SET customer_payment_link_enabled = FALSE WHERE id = 1");
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM customer_payment_links WHERE target_user_id IN (" + users + ")");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        if (pkg != null) {
            jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
        }
    }

    @Test
    void issuePayAndBlockWrongMember() {
        jdbc.update("UPDATE platform_payment_settings SET customer_payment_link_enabled = TRUE WHERE id = 1");
        assertTrue(feature.operational());

        UUID admin = user("admin" + DOMAIN, "SUPER_ADMIN");
        UUID target = user("target" + DOMAIN, "APPLICANT");
        UUID other = user("other" + DOMAIN, "APPLICANT");
        pkg = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'cpl-pkg', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);

        as(admin);
        Map<String, Object> issued = links.issue(new CustomerPaymentLinkService.IssueCommand(
                target, pkg, false, "support", "T-1", 72, 1));
        urlToken = String.valueOf(issued.get("urlToken"));
        assertNotNull(urlToken);

        Map<String, Object> bootstrap = links.publicBootstrap(urlToken, "127.0.0.1");
        assertFalse((Boolean) bootstrap.get("loggedIn"));

        as(other);
        Map<String, Object> wrong = links.sessionContext(urlToken, other, "127.0.0.1");
        assertFalse((Boolean) wrong.get("memberMatches"));

        as(target);
        Map<String, Object> session = links.sessionContext(urlToken, target, "127.0.0.1");
        assertTrue((Boolean) session.get("memberMatches"));
        long before = credits.getBalance(target);

        Map<String, Object> order = links.startPayment(urlToken, target, pkg, "US", "MOCK", "MOCK_CARD", "cpl-1");
        String orderNo = String.valueOf(order.get("orderNo"));
        long minor = ((Number) order.get("chargeAmountMinor")).longValue();
        links.confirmPayment(urlToken, target, orderNo, "SUCCESS", minor, null);
        assertTrue(credits.getBalance(target) > before);

        Map<String, Object> after = links.sessionContext(urlToken, target, "127.0.0.1");
        assertEquals("USED", after.get("linkStatus"));
    }

  private UUID user(String email, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, signup_intent, nickname, username, display_name, account_status, country_code, birth_date, created_at, updated_at)
                VALUES (?, ?, 'hash', ?, 'APPLICANT', ?, ?, ?, 'ACTIVE', 'KR', '1995-01-01', NOW(), NOW())
                """, id, email, role, email, email, email);
        jdbc.update("INSERT INTO user_credits (user_id, balance, updated_at) VALUES (?, 0, NOW())", id);
        return id;
    }

    private void as(UUID userId) {
        String role = jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, userId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}