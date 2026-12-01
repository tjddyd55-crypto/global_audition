package com.audition.platform.application.iap;

import com.audition.platform.application.org.JdbcCreditLotStore;
import com.audition.platform.domain.iap.IapSettlementFact;
import com.audition.platform.domain.iap.IapSettlementFactRepository;
import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.payment.PaymentOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class IapSettlementRecorder {

    private static final long HQ_SHARE_BPS = 6000;
    private static final long COUNTRY_SHARE_BPS = 4000;

    private final IapSettlementFactRepository facts;
    private final JdbcTemplate jdbc;
    private final JdbcCreditLotStore creditLots;

    public IapSettlementRecorder(
            IapSettlementFactRepository facts,
            JdbcTemplate jdbc,
            @Autowired(required = false) JdbcCreditLotStore creditLots) {
        this.facts = facts;
        this.jdbc = jdbc;
        this.creditLots = creditLots;
    }

    @Transactional
    public void recordPurchase(PaymentOrder order, IapStoreReceipt receipt, IapChannel channel) {
        IapSettlementFact row = facts.findByPaymentOrderId(order.getId()).orElseGet(IapSettlementFact::new);
        if (row.getId() == null) {
            row.setPaymentOrderId(order.getId());
            row.setCreatedAt(Instant.now());
        }
        row.setReceiptId(receipt.getId());
        row.setChannel(channel.name());
        row.setChargeCurrency(order.getChargeCurrency() != null ? order.getChargeCurrency() : order.getCurrency());
        row.setChargeAmountMinor(order.getChargeAmountMinor());
        long issued = order.getCredits() + order.getBonusCredits();
        row.setCreditsIssued(issued);
        long remaining = creditLots == null ? issued : creditLots.paidRemaining(order.getId());
        long used = Math.max(0, issued - remaining);
        row.setCreditsUsed(used);
        row.setFreePointCredits(0);
        row.setApplicantCountry(userCountry(order.getUserId()));
        row.setStoreCountry(order.getPaymentCountry());
        row.setSettlementCountry(firstNonBlank(order.getPaymentCountry(), userCountry(order.getUserId())));
        row.setAgencyCountry(null);
        recalcShares(row);
        row.setPhase("EXPECTED");
        row.setFeeSource(row.getStoreFeeMinor() == null ? null : "PROVIDER_PENDING");
        row.setUpdatedAt(Instant.now());
        facts.save(row);
    }

    @Transactional
    public void applyRefundFinancials(UUID paymentOrderId, long refundMinor, Long storeFeeMinor, Long taxMinor) {
        IapSettlementFact row = facts.findByPaymentOrderId(paymentOrderId).orElseThrow();
        row.setRefundMinor(row.getRefundMinor() + refundMinor);
        if (storeFeeMinor != null) {
            row.setStoreFeeMinor(storeFeeMinor);
            row.setFeeSource("STORE_REPORT");
        }
        if (taxMinor != null) {
            row.setTaxMinor(taxMinor);
        }
        recalcShares(row);
        row.setUpdatedAt(Instant.now());
        facts.save(row);
    }

    private void recalcShares(IapSettlementFact row) {
        if (row.getChargeAmountMinor() == null) {
            return;
        }
        long net = row.getChargeAmountMinor() - row.getRefundMinor();
        if (row.getStoreFeeMinor() != null) {
            net -= row.getStoreFeeMinor();
        }
        if (row.getTaxMinor() != null) {
            net -= row.getTaxMinor();
        }
        row.setNetProceedsMinor(net);
        row.setHqShareMinor(net * HQ_SHARE_BPS / 10_000);
        row.setCountryShareMinor(net * COUNTRY_SHARE_BPS / 10_000);
    }

    private String userCountry(UUID userId) {
        if (userId == null) {
            return null;
        }
        try {
            return jdbc.queryForObject("SELECT country_code FROM users WHERE id = ?", String.class, userId);
        } catch (Exception ex) {
            return null;
        }
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.trim().toUpperCase();
        }
        if (b != null && !b.isBlank()) {
            return b.trim().toUpperCase();
        }
        return null;
    }
}