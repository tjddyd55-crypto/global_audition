package com.audition.platform.application.credit;

import com.audition.platform.api.dto.CreditPackageUpsertRequest;
import com.audition.platform.application.payment.PaymentService;
import com.audition.platform.domain.credit.CreditPackageRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Catalog policy on the existing order and wallet path. Store sandbox purchases are not executed here.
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
class CreditProductPolicyIT {

    private static final String DOMAIN = "@credit.policy.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CreditCatalogSeedService seed;
    @Autowired private CreditPurchasePolicyService purchasePolicy;
    @Autowired private CreditProductPolicy productPolicy;
    @Autowired private SuperAdminCreditPackageService packages;
    @Autowired private CreditCatalogService catalog;
    @Autowired private PaymentService payments;
    @Autowired private com.audition.platform.application.credit.CreditService credits;
    @Autowired private com.audition.platform.application.iap.IapPaymentService iap;
    @Autowired private com.audition.platform.application.credit.CreditProductEconomicsService economics;
    @Autowired private CreditPackageRepository packageRepository;

    private UUID userId;
    private UUID adminId;
    private UUID extraPackage;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 5, customer_payment_link_ttl_hours = 72 WHERE id = 1");
        jdbc.update("UPDATE platform_store_fee_policies SET fee_rate_bps = NULL, program_status = 'UNCONFIRMED'");
        if (userId != null) {
            jdbc.update("DELETE FROM credit_transactions WHERE user_id = ?", userId);
            jdbc.update("DELETE FROM user_credits WHERE user_id = ?", userId);
            jdbc.update("DELETE FROM point_entries WHERE user_id = ?", userId);
            jdbc.update("DELETE FROM payment_orders WHERE user_id = ?", userId);
            jdbc.update("DELETE FROM users WHERE id = ?", userId);
        }
        if (extraPackage != null) {
            jdbc.update("DELETE FROM iap_store_products WHERE credit_package_id = ?", extraPackage);
            jdbc.update("DELETE FROM credit_package_countries WHERE package_id = ?", extraPackage);
            jdbc.update("DELETE FROM credit_packages WHERE id = ?", extraPackage);
        }
        if (adminId != null) {
            asUser(adminId, "SUPER_ADMIN");
            seed.reconcile();
            jdbc.update("DELETE FROM admin_logs WHERE admin_id = ?", adminId);
            jdbc.update("DELETE FROM users WHERE id = ?", adminId);
        }
        jdbc.update("""
                UPDATE credit_packages
                   SET name = credits::text || ' Credits',
                       price = credits,
                       bonus_credits = 0,
                       active = TRUE,
                       featured = FALSE,
                       toss_enabled = TRUE,
                       paypal_enabled = TRUE,
                       personal_link_enabled = TRUE
                 WHERE product_code IS NOT NULL
                """);
        userId = null;
        adminId = null;
        extraPackage = null;
        SecurityContextHolder.clearContext();
    }

    @Test
    void seedsSixProductsWithoutDuplicatesAndReconcilesLegacyTenCreditPackage() {
        asAdmin();
        Map<String, Object> first = seed.reconcile();
        Map<String, Object> second = seed.reconcile();
        assertEquals(6, count("SELECT COUNT(*) FROM credit_packages WHERE product_code LIKE 'credits_%'"));
        assertEquals(0, ((Number) second.get("inserted")).intValue());
        assertEquals(0, ((Number) first.get("inserted")).intValue());

        UUID legacy = UUID.randomUUID();
        UUID mapping = UUID.randomUUID();
        jdbc.update("DELETE FROM iap_store_products WHERE credit_package_id IN (SELECT id FROM credit_packages WHERE product_code = 'credits_010')");
        jdbc.update("DELETE FROM credit_packages WHERE product_code = 'credits_010'");
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, '10 Credits', 10, 10, 0, TRUE, 0, NOW(), NOW())
                """, legacy);
        jdbc.update("""
                INSERT INTO iap_store_products (
                    id, credit_package_id, google_product_id, google_enabled, apple_enabled, active, sort_order, created_at, updated_at)
                VALUES (?, ?, 'ga_credits_010', FALSE, FALSE, TRUE, 0, NOW(), NOW())
                """, mapping, legacy);
        seed.reconcile();
        assertEquals(1, count("SELECT COUNT(*) FROM credit_packages WHERE credits = 10 AND product_code = 'credits_010'"));
        assertEquals("credits_010", jdbc.queryForObject(
                "SELECT google_product_id FROM iap_store_products WHERE credit_package_id = ?", String.class, legacy));
        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT google_enabled FROM iap_store_products WHERE credit_package_id = ?", Boolean.class, legacy));
        assertEquals("UNREGISTERED", jdbc.queryForObject(
                "SELECT google_registration_status FROM iap_store_products WHERE credit_package_id = ?", String.class, legacy));
    }

    @Test
    void deactivatesOneAndThreeCreditProductsWithoutDeletingHistory() {
        asAdmin();
        UUID tiny = UUID.randomUUID();
        extraPackage = tiny;
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, '1 Credit', 1, 1, 0, TRUE, 0, NOW(), NOW())
                """, tiny);
        seed.reconcile();
        assertEquals(Boolean.FALSE, jdbc.queryForObject("SELECT active FROM credit_packages WHERE id = ?", Boolean.class, tiny));
        assertEquals(1, count("SELECT COUNT(*) FROM credit_packages WHERE id = '" + tiny + "'"));
        extraPackage = tiny;
    }

    @Test
    void enforcesMinimumInactiveChannelsFeaturedOrderAndNewProducts() {
        asAdmin();
        Map<String, Object> before = purchasePolicy.current();
        assertEquals(5, ((Number) before.get("minCreditPurchase")).intValue());
        purchasePolicy.update(8, 48);
        assertEquals(8, ((Number) purchasePolicy.current().get("minCreditPurchase")).intValue());
        assertTrue(count("SELECT COUNT(*) FROM admin_logs WHERE action = 'CREDIT_PURCHASE_POLICY_UPDATE'") >= 1);

        UUID five = packageId("credits_005");
        userId = applicant();
        asUser(userId, "APPLICANT");
        ResponseStatusException below = assertThrows(ResponseStatusException.class,
                () -> payments.createOrder(userId, five, "US", "MOCK", "MOCK_CARD", "below-min"));
        assertEquals("BELOW_MIN_PURCHASE", below.getReason());

        asAdmin();
        purchasePolicy.update(5, 72);
        CreditPackageUpsertRequest inactive = baseRequest("5 Credits", 5, false);
        packages.update(five, inactive);
        asUser(userId, "APPLICANT");
        ResponseStatusException hidden = assertThrows(ResponseStatusException.class,
                () -> payments.createOrder(userId, five, "US", "MOCK", "MOCK_CARD", "inactive"));
        assertEquals("PACKAGE_INACTIVE", hidden.getReason());

        asAdmin();
        CreditPackageUpsertRequest restored = baseRequest("5 Credits", 5, true);
        restored.setFeatured(true);
        restored.setSortOrder(1);
        restored.setTossEnabled(false);
        restored.setPaypalEnabled(true);
        packages.update(five, restored);
        asUser(userId, "APPLICANT");
        var stored = packageRepository.findById(five).orElseThrow();
        ResponseStatusException tossOff = assertThrows(ResponseStatusException.class,
                () -> productPolicy.assertPurchasable(stored, "TOSS", false, "US"));
        assertEquals("TOSS_CHANNEL_DISABLED", tossOff.getReason());

        asAdmin();
        CreditPackageUpsertRequest created = baseRequest("200 Credits", 200, true);
        created.setProductCode("credits_200");
        created.setSortOrder(200);
        var row = packages.create(created);
        extraPackage = UUID.fromString(row.getId());
        assertEquals("credits_200", row.getProductCode());
        assertTrue(catalog.listForSale("WEB", "US").stream().anyMatch(item -> item.isFeatured() && "5 Credits".equals(item.getName())));
        List<String> names = catalog.listForSale("WEB", null).stream().map(item -> item.getName()).toList();
        assertTrue(names.indexOf("5 Credits") < names.indexOf("200 Credits"));
    }

    @Test
    void snapshotsOrderAndDoesNotDoubleGrantOrTouchPoints() {
        asAdmin();
        purchasePolicy.update(5, 72);
        CreditPackageUpsertRequest open = baseRequest("5 Credits", 5, true);
        open.setTossEnabled(true);
        packages.update(packageId("credits_005"), open);
        userId = applicant();
        asUser(userId, "APPLICANT");
        UUID pkg = packageId("credits_005");
        Map<String, Object> created = payments.createOrder(userId, pkg, "US", "MOCK", "MOCK_CARD", "policy-grant");
        String orderNo = (String) created.get("orderNo");
        long minor = ((Number) created.get("chargeAmountMinor")).longValue();
        payments.confirm(userId, orderNo, "SUCCESS", minor, null);
        payments.confirm(userId, orderNo, "SUCCESS", minor, null);
        assertEquals(5L, credits.getBalance(userId));
        assertEquals(1, count("SELECT COUNT(*) FROM credit_transactions WHERE user_id = '" + userId + "' AND reference_id = '" + orderNo + "'"));
        assertEquals(0, count("SELECT COUNT(*) FROM point_entries WHERE user_id = '" + userId + "'"));
        assertEquals("credits_005", jdbc.queryForObject("SELECT product_code FROM payment_orders WHERE order_no = ?", String.class, orderNo));
        assertEquals("WEB_MOCK", jdbc.queryForObject("SELECT sale_channel FROM payment_orders WHERE order_no = ?", String.class, orderNo));

        asAdmin();
        CreditPackageUpsertRequest renamed = baseRequest("Five renamed", 5, true);
        packages.update(pkg, renamed);
        assertEquals("5 Credits", jdbc.queryForObject(
                "SELECT package_name_snapshot FROM payment_orders WHERE order_no = ?", String.class, orderNo));
        assertEquals(0, new BigDecimal("5").compareTo(jdbc.queryForObject(
                "SELECT amount FROM payment_orders WHERE order_no = ?", BigDecimal.class, orderNo)));

        Map<String, Object> view = economics.forPackage(pkg);
        assertEquals(Boolean.FALSE, view.get("targetFeeRateUsedAsSettlement"));
    }

    @Test
    void blocksUnregisteredStoreSale() {
        userId = applicant();
        UUID pkg = packageId("credits_010");
        jdbc.update("UPDATE payment_provider_configs SET enabled = TRUE WHERE id = 'GOOGLE_PLAY'");
        jdbc.update("UPDATE iap_store_products SET google_enabled = TRUE, google_registration_status = 'UNREGISTERED' WHERE credit_package_id = ?", pkg);
        try {
            asUser(userId, "APPLICANT");
            ResponseStatusException blocked = assertThrows(ResponseStatusException.class,
                    () -> iap.createOrder(userId, pkg, com.audition.platform.application.iap.IapChannel.GOOGLE_PLAY));
            assertEquals("STORE_PRODUCT_UNREGISTERED", blocked.getReason());
            assertEquals(0, count("SELECT COUNT(*) FROM payment_orders WHERE user_id = '" + userId + "'"));
        } finally {
            jdbc.update("UPDATE iap_store_products SET google_enabled = FALSE WHERE credit_package_id = ?", pkg);
            jdbc.update("UPDATE payment_provider_configs SET enabled = FALSE WHERE id = 'GOOGLE_PLAY'");
        }
    }

    private UUID packageId(String code) {
        return jdbc.queryForObject("SELECT id FROM credit_packages WHERE product_code = ?", UUID.class, code);
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private UUID applicant() {
        UUID id = UUID.randomUUID();
        String handle = "pol" + id.toString().replace("-", "").substring(0, 8);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'US', '1995-05-05')
                """, id, handle + DOMAIN, handle, handle, handle);
        return id;
    }

    private void asAdmin() {
        if (adminId == null) {
            adminId = UUID.randomUUID();
            String handle = "adm" + adminId.toString().replace("-", "").substring(0, 8);
            jdbc.update("""
                    INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                    VALUES (?, ?, 'x', 'SUPER_ADMIN', ?, ?, ?, 'KR', '1990-01-01')
                    """, adminId, handle + DOMAIN, handle, handle, handle);
        }
        asUser(adminId, "SUPER_ADMIN");
    }

    private static void asUser(UUID id, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private static CreditPackageUpsertRequest baseRequest(String name, int credits, boolean active) {
        CreditPackageUpsertRequest body = new CreditPackageUpsertRequest();
        body.setName(name);
        body.setPrice(BigDecimal.valueOf(credits));
        body.setCredits((long) credits);
        body.setBonusCredits(0L);
        body.setActive(active);
        body.setSortOrder(10);
        body.setTossEnabled(true);
        body.setPaypalEnabled(true);
        body.setPersonalLinkEnabled(true);
        return body;
    }
}
