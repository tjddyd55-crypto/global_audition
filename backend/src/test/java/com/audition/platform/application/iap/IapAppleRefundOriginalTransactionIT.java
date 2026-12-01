package com.audition.platform.application.iap;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.util.List;
import java.util.Map;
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
        "app.iap.test-verifier-enabled=true",
        "app.iap.test-signing-secret=it-iap-signing-secret",
})
class IapAppleRefundOriginalTransactionIT {

    private static final String DOMAIN = "@dev.iap.origtx.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private IapRefundService refunds;
    @Autowired private ObjectMapper objectMapper;

    private UUID user;
    private UUID pkg;
    private UUID mappingId;
    private UUID orderId;
    private UUID receiptId;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM iap_refund_events WHERE store_transaction_id LIKE 'orig-%' OR original_transaction_id LIKE 'orig-%'");
        if (receiptId != null) {
            jdbc.update("DELETE FROM iap_store_receipts WHERE id = ?", receiptId);
        }
        if (orderId != null) {
            jdbc.update("DELETE FROM payment_orders WHERE id = ?", orderId);
        }
        if (user != null) {
            jdbc.update("DELETE FROM users WHERE id = ?", user);
        }
        if (mappingId != null) {
            jdbc.update("DELETE FROM iap_store_products WHERE id = ?", mappingId);
        }
        if (pkg != null) {
            jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
        }
    }

    @Test
    void refundMatchesByOriginalTransactionId() throws Exception {
        user = UUID.randomUUID();
        String handle = "orig" + user.toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'US', '1995-05-05')
                """, user, handle + DOMAIN, handle, handle, handle);
        pkg = UUID.randomUUID();
        mappingId = UUID.randomUUID();
        orderId = UUID.randomUUID();
        receiptId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'iap-orig', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
        jdbc.update("""
                INSERT INTO iap_store_products (
                    id, credit_package_id, apple_product_id, google_enabled, apple_enabled, active, sort_order, created_at, updated_at)
                VALUES (?, ?, 'credits_3_orig', FALSE, TRUE, TRUE, 0, NOW(), NOW())
                """, mappingId, pkg);
        jdbc.update("""
                INSERT INTO payment_orders (
                    id, user_id, order_no, package_id, provider, amount, currency, status, credits, bonus_credits,
                    environment, provider_config_id, method_code, credits_issued, refunded_credits, created_at, updated_at)
                VALUES (?, ?, 'ORD-ORIG-1', ?, 'APPLE_IAP', 3, 'USD', 'PAID', 0, 0,
                    'TEST', 'APPLE_IAP', 'IN_APP', 0, 0, NOW(), NOW())
                """, orderId, user, pkg);
        jdbc.update("""
                INSERT INTO iap_store_receipts (
                    id, channel, store_transaction_id, payment_order_id, user_id, credit_package_id,
                    store_product_id, environment, verification_status, consume_status, created_at, updated_at)
                VALUES (?, 'APPLE_IAP', 'orig-tx-abc', ?, ?, ?, 'credits_3_orig', 'TEST', 'VERIFIED', 'ACKED', NOW(), NOW())
                """, receiptId, orderId, user, pkg);
        Map<String, Object> res = refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                IapChannel.APPLE_IAP,
                "apple-refund-orig",
                "REFUND",
                null,
                "renew-tx-999",
                "orig-tx-abc",
                300L,
                null,
                null,
                Instant.now(),
                objectMapper.createObjectNode()));
        assertEquals("APPLIED", res.get("status"));
    }
}