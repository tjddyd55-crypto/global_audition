package com.audition.platform.application.iap;

import com.audition.platform.application.org.AttributionPlanner;
import com.audition.platform.application.org.JdbcSettlementStore;
import com.audition.platform.application.org.JdbcSettlementStore.AttributionInsert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Webhook/배치 컨텍스트에서 국가 정산 REFUND 스냅샷을 기록한다. cash link 가 없으면 생략한다.
 */
@Service
public class IapAttributionBridge {

    private static final Logger log = LoggerFactory.getLogger(IapAttributionBridge.class);

    private final JdbcSettlementStore store;

    public IapAttributionBridge(JdbcSettlementStore store) {
        this.store = store;
    }

    @Transactional
    public boolean tryRecordRefund(UUID paymentOrderId, long amountUsd, String reason, Instant occurredAt) {
        if (amountUsd < 1) {
            return false;
        }
        AttributionInsert revenue = store.revenueLink(paymentOrderId).orElse(null);
        if (revenue == null || revenue.collectedUsd() == null) {
            log.info("[iap] Refund attribution skipped; cash link missing. orderId={}", paymentOrderId);
            return false;
        }
        long already = store.refundedUsd(paymentOrderId);
        if (already + amountUsd > revenue.collectedUsd()) {
            log.warn("[iap] Refund attribution exceeds collection. orderId={}", paymentOrderId);
            return false;
        }
        AttributionInsert row = new AttributionInsert(
                UUID.randomUUID(),
                null,
                paymentOrderId,
                "REFUND",
                AttributionPlanner.ACCOUNTING,
                null,
                null,
                revenue.country(),
                null,
                null,
                occurredAt == null ? Instant.now() : occurredAt,
                null,
                amountUsd,
                revenue.paymentStatus(),
                "REFUNDED",
                null,
                null,
                AttributionPlanner.CASH_MAPPING_COLLECTED,
                AttributionPlanner.ATTRIBUTED,
                reason);
        try {
            store.insertAttribution(row);
            return true;
        } catch (DataIntegrityViolationException ex) {
            return true;
        }
    }
}