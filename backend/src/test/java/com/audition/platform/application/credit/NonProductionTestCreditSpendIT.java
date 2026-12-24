package com.audition.platform.application.credit;

import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import com.audition.platform.domain.payment.PaymentOrderStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "RAILWAY_ENVIRONMENT_NAME=development",
        "app.payment.mock.allowed=true",
        "app.iap.test.enabled=true",
})
class NonProductionTestCreditSpendIT {

    private static final String DOMAIN = "@dev.test.credit.spend.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CreditService credits;
    @Autowired private PaymentOrderRepository orders;

    private UUID applicant;
    private UUID pkg;
    private long originalFee;

    @BeforeEach
    void setUp() {
        originalFee = jdbc.queryForObject("SELECT amount_usd FROM platform_application_fee WHERE id = 1", Long.class);
        jdbc.update("UPDATE platform_application_fee SET amount_usd = 1 WHERE id = 1");
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
        applicant = user();
        pkg = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'dev-test-credit', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
    }

    @AfterEach
    void cleanup() {
        jdbc.update("UPDATE platform_application_fee SET amount_usd = ? WHERE id = 1", originalFee);
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
    }

    @Test
    void developmentSpendsTestGrantedCredits() {
        PaymentOrder testOrder = paidTestOrder();
        assertEquals(3L, credits.applyChargeFromPaymentOrder(testOrder));
        assertEquals(3L, credits.getTestBalance(applicant));
        assertEquals(3L, credits.getSpendableBalance(applicant));

        credits.useCredits(applicant, CreditPolicyKey.AUDITION_APPLY, UUID.randomUUID().toString());
        assertEquals(2L, credits.getBalance(applicant));
        assertEquals(2L, credits.getTestBalance(applicant));
        assertEquals(2L, credits.getSpendableBalance(applicant));
    }

    private PaymentOrder paidTestOrder() {
        PaymentOrder order = new PaymentOrder();
        order.setOrderNo("ORD-DEV-TC-" + UUID.randomUUID().toString().replace("-", ""));
        order.setUserId(applicant);
        order.setPackageId(pkg);
        order.setProvider("GOOGLE_PLAY");
        order.setProviderConfigId("GOOGLE_PLAY");
        order.setMethodCode("IAP");
        order.setAmount(BigDecimal.valueOf(3));
        order.setCurrency("USD");
        order.setChargeCurrency("USD");
        order.setChargeAmountMinor(300L);
        order.setCredits(3);
        order.setBonusCredits(0);
        order.setEnvironment("TEST");
        order.setStatus(PaymentOrderStatus.PAID);
        order.setPaymentCountry("US");
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        order.setPaidAt(Instant.now());
        return orders.save(order);
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String handle = "td" + id.toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, account_status, created_at, updated_at)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'US', 'ACTIVE', NOW(), NOW())
                """, id, handle + DOMAIN, handle, handle, handle);
        return id;
    }
}
