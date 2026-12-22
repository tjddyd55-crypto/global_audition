package com.audition.platform.application.iap;

import com.audition.platform.domain.iap.IapSettlementFact;
import com.audition.platform.domain.iap.IapSettlementFactRepository;
import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.payment.PaymentOrder;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IapSettlementRecorderShareTest {

    @Test
    void livePurchaseUsesCountryContractRateInsteadOfFixedSixtyForty() {
        IapSettlementFactRepository facts = mock(IapSettlementFactRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(facts.findByPaymentOrderId(any())).thenReturn(Optional.empty());
        when(facts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(jdbc.queryForObject(eq("SELECT country_code FROM users WHERE id = ?"), eq(String.class), any()))
                .thenReturn("MN");
        stubShareLookup(jdbc, 2500);

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        PaymentOrder order = liveOrder(10_000);
        recorder.recordPurchase(order, receipt(order), IapChannel.GOOGLE_PLAY);

        IapSettlementFact saved = captureSaved(facts);
        assertEquals(10_000L, saved.getNetProceedsMinor());
        assertEquals(2_500L, saved.getCountryShareMinor());
        assertEquals(7_500L, saved.getHqShareMinor());
        assertEquals(2500, saved.getCountryShareBps());
        assertTrue(saved.isShareTermsCaptured());
    }

    @Test
    void testPurchaseDoesNotEnterPartnerShare() {
        IapSettlementFactRepository facts = mock(IapSettlementFactRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(facts.findByPaymentOrderId(any())).thenReturn(Optional.empty());
        when(facts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(jdbc.queryForObject(eq("SELECT country_code FROM users WHERE id = ?"), eq(String.class), any()))
                .thenReturn("MN");

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        PaymentOrder order = liveOrder(10_000);
        order.setEnvironment("TEST");
        recorder.recordPurchase(order, receipt(order), IapChannel.APPLE_IAP);

        IapSettlementFact saved = captureSaved(facts);
        assertEquals(10_000L, saved.getNetProceedsMinor());
        assertNull(saved.getHqShareMinor());
        assertNull(saved.getCountryShareMinor());
    }

    @Test
    void missingContractRateLeavesSharesUnset() {
        IapSettlementFactRepository facts = mock(IapSettlementFactRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(facts.findByPaymentOrderId(any())).thenReturn(Optional.empty());
        when(facts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(jdbc.queryForObject(eq("SELECT country_code FROM users WHERE id = ?"), eq(String.class), any()))
                .thenReturn("MN");
        when(jdbc.query(anyString(), any(RowMapper.class), any(), any(), any())).thenReturn(List.of());

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        PaymentOrder order = liveOrder(10_000);
        recorder.recordPurchase(order, receipt(order), IapChannel.GOOGLE_PLAY);

        IapSettlementFact saved = captureSaved(facts);
        assertNull(saved.getHqShareMinor());
        assertNull(saved.getCountryShareMinor());
        assertTrue(saved.isShareTermsCaptured());
        assertNull(saved.getCountryShareBps());
    }

    @Test
    void refundKeepsOriginalShareRateAfterContractRateChanges() {
        AtomicReference<IapSettlementFact> stored = new AtomicReference<>();
        IapSettlementFactRepository facts = mockFacts(stored);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(eq("SELECT country_code FROM users WHERE id = ?"), eq(String.class), any()))
                .thenReturn("MN");
        when(jdbc.queryForObject(eq("SELECT environment FROM payment_orders WHERE id = ?"), eq(String.class), any()))
                .thenReturn("LIVE");
        stubShareLookup(jdbc, 2500);

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        PaymentOrder order = liveOrder(10_000);
        recorder.recordPurchase(order, receipt(order), IapChannel.GOOGLE_PLAY);

        stubShareLookup(jdbc, 4000);
        recorder.applyRefundFinancials(order.getId(), 4_000, null, null);

        IapSettlementFact refunded = stored.get();
        assertEquals(6_000L, refunded.getNetProceedsMinor());
        assertEquals(1_500L, refunded.getCountryShareMinor());
        assertEquals(4_500L, refunded.getHqShareMinor());
        assertEquals(2500, refunded.getCountryShareBps());
    }

    @Test
    void refundKeepsOriginalShareRateAfterContractEnds() {
        AtomicReference<IapSettlementFact> stored = new AtomicReference<>();
        IapSettlementFactRepository facts = mockFacts(stored);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(eq("SELECT country_code FROM users WHERE id = ?"), eq(String.class), any()))
                .thenReturn("MN");
        when(jdbc.queryForObject(eq("SELECT environment FROM payment_orders WHERE id = ?"), eq(String.class), any()))
                .thenReturn("LIVE");
        stubShareLookup(jdbc, 2500);

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        PaymentOrder order = liveOrder(10_000);
        recorder.recordPurchase(order, receipt(order), IapChannel.GOOGLE_PLAY);

        when(jdbc.query(anyString(), any(RowMapper.class), any(), any(), any())).thenReturn(List.of());
        recorder.applyRefundFinancials(order.getId(), 4_000, null, null);

        IapSettlementFact refunded = stored.get();
        assertEquals(6_000L, refunded.getNetProceedsMinor());
        assertEquals(1_500L, refunded.getCountryShareMinor());
        assertEquals(4_500L, refunded.getHqShareMinor());
        assertEquals(2500, refunded.getCountryShareBps());
    }

    @Test
    void legacyRefundReconstructsShareRateFromPurchaseDateNotToday() {
        AtomicReference<IapSettlementFact> stored = new AtomicReference<>();
        IapSettlementFactRepository facts = mockFacts(stored);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(eq("SELECT environment FROM payment_orders WHERE id = ?"), eq(String.class), any()))
                .thenReturn("LIVE");

        UUID orderId = UUID.randomUUID();
        IapSettlementFact legacy = new IapSettlementFact();
        legacy.setId(UUID.randomUUID());
        legacy.setPaymentOrderId(orderId);
        legacy.setChargeAmountMinor(10_000L);
        legacy.setSettlementCountry("MN");
        legacy.setShareTermsCaptured(false);
        legacy.setCreatedAt(Instant.parse("2026-03-10T08:00:00Z"));
        stored.set(legacy);

        LocalDate purchaseDate = LocalDate.of(2026, 3, 10);
        UUID versionId = UUID.randomUUID();
        when(jdbc.query(anyString(), any(RowMapper.class), eq("MN"), eq(purchaseDate), eq(purchaseDate)))
                .thenReturn(List.of(new IapSettlementRecorder.ShareTerms(versionId, 2500)));
        when(jdbc.query(anyString(), any(RowMapper.class), eq("MN"), eq(LocalDate.now(java.time.ZoneOffset.UTC)),
                eq(LocalDate.now(java.time.ZoneOffset.UTC))))
                .thenReturn(List.of(new IapSettlementRecorder.ShareTerms(UUID.randomUUID(), 4000)));

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        recorder.applyRefundFinancials(orderId, 4_000, null, null);

        IapSettlementFact refunded = stored.get();
        assertEquals(6_000L, refunded.getNetProceedsMinor());
        assertEquals(1_500L, refunded.getCountryShareMinor());
        assertEquals(4_500L, refunded.getHqShareMinor());
        assertEquals(2500, refunded.getCountryShareBps());
        assertEquals(versionId, refunded.getContractVersionId());
        assertTrue(refunded.isShareTermsCaptured());
    }

    @Test
    void refundDoesNotApplyLaterContractWhenPurchaseHadNoRate() {
        AtomicReference<IapSettlementFact> stored = new AtomicReference<>();
        IapSettlementFactRepository facts = mockFacts(stored);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(eq("SELECT country_code FROM users WHERE id = ?"), eq(String.class), any()))
                .thenReturn("MN");
        when(jdbc.queryForObject(eq("SELECT environment FROM payment_orders WHERE id = ?"), eq(String.class), any()))
                .thenReturn("LIVE");
        when(jdbc.query(anyString(), any(RowMapper.class), any(), any(), any())).thenReturn(List.of());

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        PaymentOrder order = liveOrder(10_000);
        recorder.recordPurchase(order, receipt(order), IapChannel.GOOGLE_PLAY);

        stubShareLookup(jdbc, 4000);
        recorder.applyRefundFinancials(order.getId(), 4_000, null, null);

        IapSettlementFact refunded = stored.get();
        assertEquals(6_000L, refunded.getNetProceedsMinor());
        assertNull(refunded.getCountryShareMinor());
        assertNull(refunded.getHqShareMinor());
        assertNull(refunded.getCountryShareBps());
    }

    private static IapSettlementFactRepository mockFacts(AtomicReference<IapSettlementFact> stored) {
        IapSettlementFactRepository facts = mock(IapSettlementFactRepository.class);
        when(facts.findByPaymentOrderId(any())).thenAnswer(invocation -> Optional.ofNullable(stored.get()));
        when(facts.save(any())).thenAnswer(invocation -> {
            IapSettlementFact row = invocation.getArgument(0);
            if (row.getId() == null) {
                row.setId(UUID.randomUUID());
            }
            if (row.getCreatedAt() == null) {
                row.setCreatedAt(Instant.now());
            }
            stored.set(row);
            return row;
        });
        return facts;
    }

    private static void stubShareLookup(JdbcTemplate jdbc, int countryShareBps) {
        when(jdbc.query(anyString(), any(RowMapper.class), any(), any(), any()))
                .thenReturn(List.of(new IapSettlementRecorder.ShareTerms(UUID.randomUUID(), countryShareBps)));
    }

    private static PaymentOrder liveOrder(long chargeMinor) {
        PaymentOrder order = new PaymentOrder();
        order.setId(UUID.randomUUID());
        order.setUserId(UUID.randomUUID());
        order.setCredits(10);
        order.setBonusCredits(0);
        order.setChargeAmountMinor(chargeMinor);
        order.setChargeCurrency("USD");
        order.setCurrency("USD");
        order.setEnvironment("LIVE");
        return order;
    }

    private static IapStoreReceipt receipt(PaymentOrder order) {
        IapStoreReceipt receipt = new IapStoreReceipt();
        receipt.setId(UUID.randomUUID());
        receipt.setPaymentOrderId(order.getId());
        return receipt;
    }

    private static IapSettlementFact captureSaved(IapSettlementFactRepository facts) {
        org.mockito.ArgumentCaptor<IapSettlementFact> captor =
                org.mockito.ArgumentCaptor.forClass(IapSettlementFact.class);
        org.mockito.Mockito.verify(facts).save(captor.capture());
        return captor.getValue();
    }
}
