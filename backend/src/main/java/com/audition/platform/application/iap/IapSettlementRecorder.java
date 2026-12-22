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
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Records per-order IAP settlement snapshots. Partner shares follow the active country contract
 * {@code revenue_share_bps}. TEST orders keep charge facts for operations but never receive HQ/country shares.
 */
@Service
public class IapSettlementRecorder {

    private static final int BPS_DENOMINATOR = 10_000;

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
        recalcShares(row, order.getEnvironment());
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
        recalcShares(row, orderEnvironment(paymentOrderId));
        row.setUpdatedAt(Instant.now());
        facts.save(row);
    }

    private void recalcShares(IapSettlementFact row, String environment) {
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
        if (!IapEnvironmentGuard.ENV_LIVE.equals(environment)) {
            row.setHqShareMinor(null);
            row.setCountryShareMinor(null);
            return;
        }
        Integer countryShareBps = countryShareBps(row.getSettlementCountry());
        if (countryShareBps == null) {
            row.setHqShareMinor(null);
            row.setCountryShareMinor(null);
            return;
        }
        long countryShare = net * countryShareBps / BPS_DENOMINATOR;
        row.setCountryShareMinor(countryShare);
        row.setHqShareMinor(net - countryShare);
    }

    Integer countryShareBps(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) {
            return null;
        }
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<Integer> rates = jdbc.query("""
                SELECT cv.revenue_share_bps
                FROM contracts c
                JOIN contract_versions cv ON cv.contract_id = c.id
                WHERE c.country_code = ?
                  AND c.status = 'ACTIVE'
                  AND cv.version_no = (
                      SELECT MAX(inner_cv.version_no)
                      FROM contract_versions inner_cv
                      WHERE inner_cv.contract_id = c.id
                        AND inner_cv.start_date <= ?
                        AND (inner_cv.end_date IS NULL OR inner_cv.end_date >= ?)
                  )
                """, (rs, n) -> (Integer) rs.getObject("revenue_share_bps"),
                countryCode.trim().toUpperCase(), today, today);
        if (rates.size() != 1) {
            return null;
        }
        Integer rate = rates.get(0);
        if (rate == null || rate < 0 || rate > BPS_DENOMINATOR) {
            return null;
        }
        return rate;
    }

    private String orderEnvironment(UUID paymentOrderId) {
        try {
            return jdbc.queryForObject(
                    "SELECT environment FROM payment_orders WHERE id = ?", String.class, paymentOrderId);
        } catch (Exception ex) {
            return null;
        }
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
