package com.audition.platform.application.payment;

import com.audition.platform.application.credit.CreditService;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import com.audition.platform.domain.payment.PaymentOrderStatus;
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

import java.math.BigDecimal;
import java.time.Instant;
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
        "app.translation.queue.global-daily-billed-characters=80000",
        "app.translation.queue.global-monthly-billed-characters=2500000",
        "app.r2.private-access-key=prod-private-ak",
        "app.r2.private-secret-key=prod-private-sk",
        "app.r2.bucket=prod-public-test",
        "app.r2.private-bucket=prod-private-test",
        "RAILWAY_ENVIRONMENT_NAME=production",
})
class ProductionPayPalAndTestCreditBlockIT {

    private static final String DOMAIN = "@prod.paypal.block.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private PaymentService payments;
    @Autowired private PaymentOrderRepository orders;
    @Autowired private CreditService credits;
    @Autowired private PaymentEnvironmentGuard guard;

    private UUID applicant;
    private UUID pkg;

    @BeforeEach
    void setUp() {
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
        applicant = user();
        pkg = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'prod-paypal-block', 1, 1, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
    }

    @Test
    void payPalNeverAppearsAsPaymentMethodInProduction() {
        as(applicant, "APPLICANT");
        assertFalse(guard.payPalUserFacingAllowed());
        assertTrue(payments.availableMethods("US").stream().noneMatch(row -> "PAYPAL".equals(row.get("providerId"))));
        assertTrue(payments.availableMethods("JP").stream().noneMatch(row -> "PAYPAL".equals(row.get("providerId"))));
    }

    @Test
    void testEnvironmentTossPaidOrderDoesNotGrantCreditsInProduction() {
        PaymentOrder paid = tossOrder(PaymentOrderStatus.PAID);
        assertFalse(guard.paidCreditGrantAllowed("TOSS", "TEST"));
        assertThrows(MockPaymentDisabledException.class, () -> credits.applyChargeFromPaymentOrder(paid));
        assertEquals(0L, credits.getBalance(applicant));
    }

    private PaymentOrder tossOrder(PaymentOrderStatus status) {
        PaymentOrder order = new PaymentOrder();
        order.setOrderNo("ORD-PROD-TEST-" + UUID.randomUUID().toString().replace("-", ""));
        order.setUserId(applicant);
        order.setPackageId(pkg);
        order.setProvider("TOSS");
        order.setProviderConfigId("TOSS");
        order.setMethodCode("CARD");
        order.setAmount(BigDecimal.ONE);
        order.setCurrency("USD");
        order.setChargeCurrency("USD");
        order.setChargeAmountMinor(100L);
        order.setCredits(1);
        order.setBonusCredits(0);
        order.setEnvironment("TEST");
        order.setStatus(status);
        order.setPaymentCountry("US");
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        if (status == PaymentOrderStatus.PAID) {
            order.setPaidAt(Instant.now());
            order.setPaymentKey("pk-test");
        }
        return orders.save(order);
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String handle = "pp" + id.toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, account_status, created_at, updated_at)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'KR', 'ACTIVE', NOW(), NOW())
                """, id, handle + DOMAIN, handle, handle, handle);
        return id;
    }

    private static void as(UUID userId, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                userId, "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}