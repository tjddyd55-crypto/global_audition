package com.audition.platform.application.iap;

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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
class IapOrphanRefundBlocksVerifyIT {

    private static final String DOMAIN = "@dev.iap.orphan.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private IapPaymentService iap;
    @Autowired private IapRefundService refunds;
    private UUID pkg;
    private UUID mappingId;

    @BeforeEach
    void allowSmallCreditPackages() {
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM iap_refund_events");
        jdbc.update("DELETE FROM iap_store_receipts WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        if (mappingId != null) {
            jdbc.update("DELETE FROM iap_store_products WHERE id = ?", mappingId);
        }
        if (pkg != null) {
            jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
        }
        jdbc.update("UPDATE payment_provider_configs SET enabled = FALSE WHERE id = 'GOOGLE_PLAY'");
    }

    @Test
    void unknownReceiptRefundBlocksLaterVerify() {
        jdbc.update("UPDATE payment_provider_configs SET enabled = TRUE WHERE id = 'GOOGLE_PLAY'");
        UUID user = user();
        seedPackage();
        as(user, "APPLICANT");
        Map<String, Object> order = iap.createOrder(user, pkg, IapChannel.GOOGLE_PLAY);
        String orderNo = (String) order.get("orderNo");
        String unknownToken = "orphan-play-token-" + UUID.randomUUID();
        Map<String, Object> webhook = refunds.processStoreRefund(new IapRefundService.StoreRefundCommand(
                IapChannel.GOOGLE_PLAY,
                "evt-orphan-1",
                "VOIDED_PURCHASE",
                unknownToken,
                null,
                null,
                null,
                null,
                null,
                Instant.now(),
                null));
        assertEquals("UNKNOWN_RECEIPT", webhook.get("status"));
        // Replay the same purchase token that was recorded as an orphan refund event
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                iap.verifyPurchase(user, orderNo, IapChannel.GOOGLE_PLAY, "credits_3_orphan", unknownToken, null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("IAP_PURCHASE_REFUNDED", ex.getReason());
    }

    private void seedPackage() {
        pkg = UUID.randomUUID();
        mappingId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'iap-orphan', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
        jdbc.update("""
                INSERT INTO iap_store_products (
                    id, credit_package_id, google_product_id, google_enabled, apple_enabled, active, sort_order, created_at, updated_at, google_registration_status)
                VALUES (?, ?, 'credits_3_orphan', TRUE, FALSE, TRUE, 0, NOW(), NOW(), 'REGISTERED')
                """, mappingId, pkg);
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String handle = "orph" + id.toString().replace("-", "").substring(0, 8);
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