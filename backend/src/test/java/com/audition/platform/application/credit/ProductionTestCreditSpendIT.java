package com.audition.platform.application.credit;

import com.audition.platform.application.iap.IapSettlementRecorder;
import com.audition.platform.application.org.JdbcCreditLotStore;
import com.audition.platform.domain.iap.IapSettlementFact;
import com.audition.platform.domain.iap.IapSettlementFactRepository;
import com.audition.platform.domain.iap.IapStoreReceipt;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        "app.iap.apple.sandbox.enabled=true",
        "app.iap.live.enabled=false",
})
class ProductionTestCreditSpendIT {

    private static final String DOMAIN = "@prod.test.credit.spend.it";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CreditService credits;
    @Autowired private PaymentOrderRepository orders;
    @Autowired private IapSettlementRecorder settlementRecorder;
    @Autowired private IapSettlementFactRepository settlementFacts;
    @Autowired private JdbcCreditLotStore lots;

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
                VALUES (?, 'prod-test-credit', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);
    }

    @AfterEach
    void cleanup() {
        jdbc.update("UPDATE platform_application_fee SET amount_usd = ? WHERE id = 1", originalFee);
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM iap_settlement_facts WHERE payment_order_id IN (SELECT id FROM payment_orders WHERE user_id IN (" + users + "))");
        jdbc.update("DELETE FROM credit_lot_allocations WHERE lot_id IN (SELECT id FROM credit_lots WHERE user_id IN (" + users + "))");
        jdbc.update("DELETE FROM credit_lots WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
    }

    @Test
    void appleSandboxGrantIncreasesBalanceButCannotFundProductionApply() {
        PaymentOrder sandbox = paidOrder("APPLE_IAP", "TEST", 3);
        assertEquals(3L, credits.applyChargeFromPaymentOrder(sandbox));
        assertEquals(3L, credits.getBalance(applicant));
        assertEquals(3L, credits.getTestBalance(applicant));
        assertEquals(0L, credits.getSpendableBalance(applicant));

        TestCreditsNotSpendableException blocked = assertThrows(
                TestCreditsNotSpendableException.class,
                () -> credits.useCredits(applicant, CreditPolicyKey.AUDITION_APPLY, UUID.randomUUID().toString()));
        assertEquals(0L, blocked.getSpendableCredits());
        assertEquals(3L, credits.getBalance(applicant));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions WHERE user_id = ? AND type = 'USE'",
                Integer.class, applicant));
    }

    @Test
    void livePaidCreditsAndFreeCreditsSpendNormally() {
        credits.grantCredits(applicant, 2, "PROMOTION", null, null, "free");
        PaymentOrder live = paidOrder("APPLE_IAP", "LIVE", 3);
        credits.applyChargeFromPaymentOrder(live);
        assertEquals(5L, credits.getBalance(applicant));
        assertEquals(0L, credits.getTestBalance(applicant));
        assertEquals(5L, credits.getSpendableBalance(applicant));

        credits.useCredits(applicant, CreditPolicyKey.AUDITION_APPLY, UUID.randomUUID().toString());
        assertEquals(4L, credits.getBalance(applicant));
        assertEquals(4L, credits.getSpendableBalance(applicant));
    }

    @Test
    void mixedWalletSpendsLiveCreditsAndLeavesTestCreditsUntouched() {
        PaymentOrder sandbox = paidOrder("APPLE_IAP", "TEST", 3);
        credits.applyChargeFromPaymentOrder(sandbox);
        PaymentOrder live = paidOrder("APPLE_IAP", "LIVE", 3);
        credits.applyChargeFromPaymentOrder(live);

        credits.useCredits(applicant, CreditPolicyKey.AUDITION_APPLY, UUID.randomUUID().toString());
        assertEquals(5L, credits.getBalance(applicant));
        assertEquals(3L, credits.getTestBalance(applicant));
        assertEquals(2L, credits.getSpendableBalance(applicant));
    }

    @Test
    void testPurchasesStayOutOfPartnerSettlementShares() {
        PaymentOrder sandbox = paidOrder("APPLE_IAP", "TEST", 3);
        credits.applyChargeFromPaymentOrder(sandbox);
        IapStoreReceipt receipt = new IapStoreReceipt();
        settlementRecorder.recordPurchase(sandbox, receipt, com.audition.platform.application.iap.IapChannel.APPLE_IAP);

        IapSettlementFact fact = settlementFacts.findByPaymentOrderId(sandbox.getId()).orElseThrow();
        assertNull(fact.getHqShareMinor());
        assertNull(fact.getCountryShareMinor());

        lots.rebuild();
        String environment = jdbc.queryForObject(
                "SELECT ledger_environment FROM credit_lots WHERE payment_order_id = ?",
                String.class, sandbox.getId());
        assertEquals("TEST", environment);
        Integer payableLots = jdbc.queryForObject("""
                SELECT COUNT(*) FROM credit_lots
                WHERE payment_order_id = ? AND ledger_environment IN ('MOCK', 'TEST')
                """, Integer.class, sandbox.getId());
        assertTrue(payableLots != null && payableLots >= 1);
        Integer liveShares = jdbc.queryForObject("""
                SELECT COUNT(*) FROM iap_settlement_facts
                WHERE payment_order_id = ? AND (hq_share_minor IS NOT NULL OR country_share_minor IS NOT NULL)
                """, Integer.class, sandbox.getId());
        assertEquals(0, liveShares);
    }

    private PaymentOrder paidOrder(String provider, String environment, long creditsAmount) {
        PaymentOrder order = new PaymentOrder();
        order.setOrderNo("ORD-PROD-TC-" + UUID.randomUUID().toString().replace("-", ""));
        order.setUserId(applicant);
        order.setPackageId(pkg);
        order.setProvider(provider);
        order.setProviderConfigId(provider);
        order.setMethodCode("IAP");
        order.setAmount(BigDecimal.valueOf(creditsAmount));
        order.setCurrency("USD");
        order.setChargeCurrency("USD");
        order.setChargeAmountMinor(creditsAmount * 100);
        order.setCredits(creditsAmount);
        order.setBonusCredits(0);
        order.setEnvironment(environment);
        order.setStatus(PaymentOrderStatus.PAID);
        order.setPaymentCountry("US");
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        order.setPaidAt(Instant.now());
        order.setPaymentKey("pk-" + environment.toLowerCase());
        return orders.save(order);
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        String handle = "tc" + id.toString().substring(0, 8);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, account_status, created_at, updated_at)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, 'US', 'ACTIVE', NOW(), NOW())
                """, id, handle + DOMAIN, handle, handle, handle);
        return id;
    }
}
