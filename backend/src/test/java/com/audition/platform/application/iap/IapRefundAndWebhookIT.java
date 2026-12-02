package com.audition.platform.application.iap;

import com.audition.platform.application.credit.CreditService;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
class IapRefundAndWebhookIT {

    private static final String DOMAIN = "@dev.iap.refund.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private IapPaymentService iap;
    @Autowired private IapTestPurchaseVerifier testVerifier;
    @Autowired private IapGoogleRtdnService googleRtdn;
    @Autowired private IapAppleNotificationService apple;
    @Autowired private IapAppleJwsVerifier appleJws;
    @Autowired private CreditService credits;
    @Autowired private ObjectMapper objectMapper;

    private UUID pkg;
    private UUID mappingId;
    private UUID user;

    @BeforeEach
    void allowSmallCreditPackages() {
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM iap_refund_events WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM iap_settlement_facts WHERE payment_order_id IN (SELECT id FROM payment_orders WHERE user_id IN (" + users + "))");
        jdbc.update("DELETE FROM iap_store_receipts WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        if (mappingId != null) {
            jdbc.update("DELETE FROM iap_store_products WHERE id = ?", mappingId);
        }
        if (pkg != null) {
            jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
        }
        jdbc.update("UPDATE payment_provider_configs SET enabled = FALSE WHERE id IN ('GOOGLE_PLAY', 'APPLE_IAP')");
    }

    @Test
    void googleRtdnRefundIsIdempotentAndRevokesCredits() throws Exception {
        jdbc.update("UPDATE payment_provider_configs SET enabled = TRUE WHERE id = 'GOOGLE_PLAY'");
        user = applicant();
        seedPackage();
        as(user, "APPLICANT");
        Map<String, Object> order = iap.createOrder(user, pkg, IapChannel.GOOGLE_PLAY);
        String orderNo = (String) order.get("orderNo");
        String productId = "credits_3_test";
        String token = testVerifier.mintToken(IapChannel.GOOGLE_PLAY, orderNo, productId, user);
        iap.verifyPurchase(user, orderNo, IapChannel.GOOGLE_PLAY, productId, token, null);
        assertEquals(3L, credits.getBalance(user));
        String inner = objectMapper.writeValueAsString(java.util.Map.of(
                "packageName", "com.globalaudition.app",
                "eventTimeMillis", String.valueOf(System.currentTimeMillis()),
                "oneTimeProductNotification", java.util.Map.of(
                        "notificationType", 2,
                        "purchaseToken", token,
                        "sku", productId)));
        String envelope = objectMapper.writeValueAsString(java.util.Map.of(
                "message", java.util.Map.of(
                        "messageId", "msg-1",
                        "data", Base64.getEncoder().encodeToString(inner.getBytes(StandardCharsets.UTF_8)))));
        Map<String, Object> first = googleRtdn.receivePubSubPush(envelope, null);
        assertEquals("APPLIED", first.get("status"));
        assertEquals(0L, credits.getBalance(user));
        Map<String, Object> dup = googleRtdn.receivePubSubPush(envelope, null);
        assertEquals("DUPLICATE", dup.get("status"));
    }

    @Test
    void appleRefundResolvesByOriginalTransactionId() throws Exception {
        jdbc.update("UPDATE payment_provider_configs SET enabled = TRUE WHERE id = 'APPLE_IAP'");
        user = applicant();
        seedPackageApple();
        as(user, "APPLICANT");
        Map<String, Object> order = iap.createOrder(user, pkg, IapChannel.APPLE_IAP);
        String orderNo = (String) order.get("orderNo");
        String productId = "credits_3_apple";
        String token = testVerifier.mintToken(IapChannel.APPLE_IAP, orderNo, productId, user);
        iap.verifyPurchase(user, orderNo, IapChannel.APPLE_IAP, productId, token, null);
        String storeTx = jdbc.queryForObject(
                "SELECT store_transaction_id FROM iap_store_receipts WHERE user_id = ? LIMIT 1",
                String.class,
                user);
        String txPayload = objectMapper.writeValueAsString(java.util.Map.of(
                "transactionId", "apple-renew-tx",
                "originalTransactionId", storeTx,
                "productId", productId));
        String signedTx = appleJws.mintTestJws(txPayload);
        String payload = objectMapper.writeValueAsString(java.util.Map.of(
                "notificationType", "REFUND",
                "notificationUUID", "notif-orig-tx",
                "data", java.util.Map.of("signedTransactionInfo", signedTx)));
        String signedPayload = appleJws.mintTestJws(payload);
        String body = objectMapper.writeValueAsString(java.util.Map.of("signedPayload", signedPayload));
        Map<String, Object> res = apple.receive(body);
        assertEquals("APPLIED", res.get("status"));
    }

    @Test
    void appleRefundWebhookUsesTestJws() throws Exception {
        jdbc.update("UPDATE payment_provider_configs SET enabled = TRUE WHERE id = 'APPLE_IAP'");
        user = applicant();
        seedPackageApple();
        as(user, "APPLICANT");
        Map<String, Object> order = iap.createOrder(user, pkg, IapChannel.APPLE_IAP);
        String orderNo = (String) order.get("orderNo");
        String productId = "credits_3_apple";
        String token = testVerifier.mintToken(IapChannel.APPLE_IAP, orderNo, productId, user);
        iap.verifyPurchase(user, orderNo, IapChannel.APPLE_IAP, productId, token, null);
        String txPayload = objectMapper.writeValueAsString(java.util.Map.of(
                "transactionId", token, "productId", productId));
        String signedTx = appleJws.mintTestJws(txPayload);
        String payload = objectMapper.writeValueAsString(java.util.Map.of(
                "notificationType", "REFUND",
                "notificationUUID", "notif-1",
                "data", java.util.Map.of("signedTransactionInfo", signedTx)));
        String signedPayload = appleJws.mintTestJws(payload);
        String body = objectMapper.writeValueAsString(java.util.Map.of("signedPayload", signedPayload));
        Map<String, Object> res = apple.receive(body);
        assertEquals("APPLIED", res.get("status"));
        assertEquals(0L, credits.getBalance(user));
    }

    private void seedPackage() {
        pkg = UUID.randomUUID();
        mappingId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'iap-refund', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
        jdbc.update("""
                INSERT INTO iap_store_products (
                    id, credit_package_id, google_product_id, google_enabled, apple_enabled, active, sort_order, created_at, updated_at, google_registration_status)
                VALUES (?, ?, 'credits_3_test', TRUE, FALSE, TRUE, 0, NOW(), NOW(), 'REGISTERED')
                """, mappingId, pkg);
    }

    private void seedPackageApple() {
        pkg = UUID.randomUUID();
        mappingId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'iap-refund-apple', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
        jdbc.update("""
                INSERT INTO iap_store_products (
                    id, credit_package_id, apple_product_id, google_enabled, apple_enabled, active, sort_order, created_at, updated_at, apple_registration_status)
                VALUES (?, ?, 'credits_3_apple', FALSE, TRUE, TRUE, 0, NOW(), NOW(), 'REGISTERED')
                """, mappingId, pkg);
    }

    private UUID applicant() {
        UUID id = UUID.randomUUID();
        String handle = "iapr" + id.toString().replace("-", "").substring(0, 8);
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