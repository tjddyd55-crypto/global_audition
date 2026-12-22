package com.audition.platform.application.iap;

import com.audition.platform.domain.iap.IapSettlementFact;
import com.audition.platform.domain.iap.IapSettlementFactRepository;
import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.payment.PaymentOrder;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        when(jdbc.query(anyString(), any(RowMapper.class), any(), any(), any())).thenReturn(List.of(2500));

        IapSettlementRecorder recorder = new IapSettlementRecorder(facts, jdbc, null);
        PaymentOrder order = liveOrder(10_000);
        IapStoreReceipt receipt = receipt(order);
        recorder.recordPurchase(order, receipt, IapChannel.GOOGLE_PLAY);

        IapSettlementFact saved = captureSaved(facts);
        assertEquals(10_000L, saved.getNetProceedsMinor());
        assertEquals(2_500L, saved.getCountryShareMinor());
        assertEquals(7_500L, saved.getHqShareMinor());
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
        recorder.recordPurchase(liveOrder(10_000), receipt(liveOrder(10_000)), IapChannel.GOOGLE_PLAY);

        IapSettlementFact saved = captureSaved(facts);
        assertNull(saved.getHqShareMinor());
        assertNull(saved.getCountryShareMinor());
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
