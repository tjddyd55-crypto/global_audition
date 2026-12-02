package com.audition.platform.application.credit;

import com.audition.platform.application.audition.cancel.ApplicationRefundProperties;
import com.audition.platform.application.org.JdbcCreditLotStore;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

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
class CreditPaidCreditPolicyIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CreditService credits;
    @Autowired private PaymentOrderRepository paymentOrders;
    @Autowired private JdbcCreditLotStore lots;
    @Autowired private ApplicationRefundProperties refundProperties;

    @Test
    void paidCreditExpiryDisabledByDefault() {
        assertEquals(0, refundProperties.getPaidCreditExpiryDays());
        assertEquals(0, refundProperties.getPaidLotExtensionDays());
    }

    @Test
    void purchasedPaidCreditRemainsOnBalanceWithoutCalendarExpiry() {
        UUID userId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'AC', '1990-01-01')
                """, userId, "paid-exp-" + userId + "@test", "u-" + userId, "u", "u");
        UUID packageId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO credit_packages (id, name, price, credits, bonus_credits) VALUES (?, ?, ?, ?, 0)",
                packageId, "policy-pkg", 5L, 5L);
        UUID paymentId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, order_no, user_id, package_id, provider, amount, currency, status, credits, bonus_credits, paid_at
                ) VALUES (?, ?, ?, ?, 'TEST', 5, 'USD', 'PAID', 5, 0, ?)
                """, paymentId, "POL-" + paymentId, userId, packageId, Timestamp.from(Instant.parse("2020-01-01T00:00:00Z")));
        credits.applyChargeFromPaymentOrder(paymentOrders.findById(paymentId).orElseThrow());
        lots.rebuild();
        long balance = credits.getBalance(userId);
        assertEquals(5, balance);
        Integer expiryColumns = jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'credit_lots'
                  AND column_name IN ('expires_at', 'valid_until')
                """, Integer.class);
        assertEquals(0, expiryColumns);
    }

    @Test
    void pointExpiryPolicyTableNotEnforcedInApplication() {
        Integer rows = jdbc.queryForObject("SELECT COUNT(*) FROM point_expiry_policy", Integer.class);
        assertNotNull(rows);
        assertEquals(0, rows, "point_expiry_policy is placeholder; no automatic point forfeiture");
    }
}