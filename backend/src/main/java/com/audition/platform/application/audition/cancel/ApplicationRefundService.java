package com.audition.platform.application.audition.cancel;

import com.audition.platform.application.casting.UserNotificationService;
import com.audition.platform.application.credit.CreditPolicyKey;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.org.AttributionPlanner;
import com.audition.platform.application.org.JdbcCreditLotStore;
import com.audition.platform.application.org.JdbcOrgStore;
import com.audition.platform.application.org.JdbcSettlementStore;
import com.audition.platform.application.org.JdbcSettlementStore.AttributionInsert;
import com.audition.platform.application.org.JdbcSettlementStore.SettlementRow;
import com.audition.platform.application.points.PointWallet;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class ApplicationRefundService {

    /** 취소 미리보기·실행 공통 추정(preview는 lot replay로 파생 allocation 갱신). */
    public record RefundEstimate(
            boolean refundable, long paidCredits, long freeCredits, long points, long settlementAdjustmentUsd) {}

    public static final String NOTIFICATION_TYPE = "AUDITION_CANCEL_REFUND";
    private static final Set<String> FROZEN_SETTLEMENT =
            Set.of("UNDER_REVIEW", "APPROVED", "PAID", "ADJUSTMENT_REQUIRED");

    private final JdbcTemplate jdbc;
    private final CreditService credits;
    private final PointWallet pointWallet;
    private final JdbcCreditLotStore lots;
    private final JdbcSettlementStore settlements;
    private final JdbcOrgStore org;
    private final UserNotificationService notifications;
    private final ApplicationRefundProperties properties;

    public ApplicationRefundService(
            JdbcTemplate jdbc,
            CreditService credits,
            PointWallet pointWallet,
            JdbcCreditLotStore lots,
            JdbcSettlementStore settlements,
            JdbcOrgStore org,
            UserNotificationService notifications,
            ApplicationRefundProperties properties) {
        this.jdbc = jdbc;
        this.credits = credits;
        this.pointWallet = pointWallet;
        this.lots = lots;
        this.settlements = settlements;
        this.org = org;
        this.notifications = notifications;
        this.properties = properties;
    }

    @Transactional
    public RefundEstimate estimateRefund(UUID applicationId, UUID auditionId) {
        if (paidWithPoints(applicationId)) {
            Long amount = jdbc.queryForObject("""
                    SELECT ABS(amount) FROM point_entries
                    WHERE kind = 'AUDITION_APPLY' AND reference_id = ? LIMIT 1
                    """, Long.class, applicationId);
            long pts = amount == null ? 0 : amount;
            return new RefundEstimate(pts > 0, 0, 0, pts, 0);
        }
        UUID applicantId = jdbc.queryForObject(
                "SELECT applicant_id FROM applications WHERE id = ?", UUID.class, applicationId);
        Optional<UseRow> use = findCreditUse(applicantId, auditionId);
        if (use.isEmpty()) {
            return new RefundEstimate(false, 0, 0, 0, 0);
        }
        UseRow row = use.get();
        if (row.credits() <= 0) {
            return new RefundEstimate(false, 0, 0, 0, 0);
        }
        BucketSplit split = bucketSplitFromLedger(row);
        long settlementAdj = estimateSettlementAdjustmentUsd(row.id(), applicationId, row.appliedFeeUsd());
        return new RefundEstimate(true, split.paid(), split.free(), 0, settlementAdj);
    }

    @Transactional
    public UUID refundApplication(UUID applicationId, UUID auditionId, UUID initiatedBy, String cancelReason) {
        return refundApplication(applicationId, auditionId, initiatedBy, cancelReason, REASON_AUDITION_CANCEL);
    }

    public static final String REASON_AUDITION_CANCEL = "AUDITION_CANCEL";
    public static final String REASON_APPLICANT_WITHDRAWAL = "APPLICANT_WITHDRAWAL";

    /** 같은 반환 경로(원장·lot 복원·정산 조정). 사유만 다르며, 철회 반환은 오디션 취소 알림을 보내지 않는다. */
    @Transactional
    public UUID refundApplication(UUID applicationId, UUID auditionId, UUID initiatedBy, String cancelReason, String refundReason) {
        RefundRow existing = findRefund(applicationId).orElse(null);
        if (existing != null && "SUCCEEDED".equals(existing.status())) {
            return existing.id();
        }
        UUID refundId = existing != null ? existing.id() : UUID.randomUUID();
        if (existing == null) {
            insertPending(refundId, applicationId, auditionId, initiatedBy, refundReason);
        } else if ("FAILED".equals(existing.status())) {
            jdbc.update(
                    "UPDATE application_refunds SET status = 'PENDING', failure_reason = NULL, updated_at = NOW() WHERE id = ?",
                    refundId);
        }
        try {
            RefundOutcome outcome = executeRefund(applicationId, auditionId, initiatedBy, refundReason);
            jdbc.update("""
                    UPDATE application_refunds SET status = 'SUCCEEDED', payment_rail = ?, credit_refund_transaction_id = ?,
                        point_refund_entry_id = ?, credit_paid_restored = ?, credit_free_restored = ?, point_amount_restored = ?,
                        completed_at = NOW(), updated_at = NOW() WHERE id = ?
                    """, outcome.rail(), outcome.creditTxId(), outcome.pointEntryId(), outcome.paidCredits(),
                    outcome.freeCredits(), outcome.points(), refundId);
            if (REASON_AUDITION_CANCEL.equals(refundReason)) {
                notifyApplicant(applicationId, auditionId, cancelReason, outcome);
            }
            org.audit(UUID.randomUUID(), "APPLICATION_REFUND_SUCCEEDED", initiatedBy, null, "APPLICATION",
                    applicationId.toString(), "audition=" + auditionId + " reason=" + refundReason);
            return refundId;
        } catch (RuntimeException ex) {
            String reason = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            jdbc.update("""
                    UPDATE application_refunds SET status = 'FAILED', failure_reason = ?, updated_at = NOW() WHERE id = ?
                    """, truncate(reason), refundId);
            org.audit(UUID.randomUUID(), "APPLICATION_REFUND_FAILED", initiatedBy, null, "APPLICATION",
                    applicationId.toString(), reason);
            throw ex;
        }
    }

    private RefundOutcome executeRefund(UUID applicationId, UUID auditionId, UUID initiatedBy, String refundReason) {
        UUID applicantId = jdbc.queryForObject(
                "SELECT applicant_id FROM applications WHERE id = ?", UUID.class, applicationId);
        if (paidWithPoints(applicationId)) {
            long pts = refundPoints(applicantId, applicationId,
                    REASON_APPLICANT_WITHDRAWAL.equals(refundReason) ? "APPLICANT_WITHDRAWAL_REFUND" : "AUDITION_CANCEL_REFUND");
            return new RefundOutcome("POINT", null, null, 0, 0, pts);
        }
        Optional<UseRow> use = findCreditUse(applicantId, auditionId);
        if (use.isEmpty()) {
            return new RefundOutcome("NONE", null, null, 0, 0, 0);
        }
        UseRow row = use.get();
        long refundCredits = row.credits();
        if (refundCredits <= 0) {
            return new RefundOutcome("NONE", null, null, 0, 0, 0);
        }
        Instant now = Instant.now();
        Instant paidRestoreAt = paidLotRestoreAt(now);
        BucketSplit split = bucketSplitFromLedger(row);
        long paid = split.paid();
        long free = split.free();
        if (split.allocations().isEmpty()) {
            insertRestore(applicationId, row.id(), "FREE", free, null, null, now);
        } else {
            for (AllocRow alloc : split.allocations()) {
                Instant occurredAt = "PAID".equals(alloc.bucket()) ? paidRestoreAt : now;
                insertRestore(
                        applicationId,
                        row.id(),
                        alloc.bucket(),
                        alloc.credits(),
                        alloc.paymentOrderId(),
                        alloc.payableUsd(),
                        occurredAt);
            }
        }
        UUID creditTxId = credits.refundAuditionApplicationFee(
                applicantId,
                applicationId,
                refundCredits,
                row.appliedFeeUsd(),
                initiatedBy,
                Math.max(0, -row.testCreditAmount()));
        recordSalesRefundIfNeeded(row.id(), applicationId, auditionId, row.appliedFeeUsd(), initiatedBy);
        lots.rebuild();
        return new RefundOutcome("CREDIT", creditTxId, null, paid, free, 0);
    }

    private long estimateSettlementAdjustmentUsd(UUID useTxId, UUID applicationId, Long appliedFeeUsd) {
        if (appliedFeeUsd == null || appliedFeeUsd <= 0) {
            return 0;
        }
        List<RevenueRow> revenues = jdbc.query("""
                SELECT attributed_country, contract_id, occurred_at
                FROM revenue_attributions
                WHERE credit_transaction_id = ? AND line_kind = 'REVENUE' AND recognition = 'SALES'
                """, (rs, n) -> new RevenueRow(
                null, null, rs.getString("attributed_country"), rs.getObject("contract_id", UUID.class), null,
                null, null, rs.getTimestamp("occurred_at").toInstant()), useTxId);
        if (revenues.isEmpty()) {
            return 0;
        }
        RevenueRow rev = revenues.get(0);
        if (rev.contractId() == null || rev.country() == null) {
            return 0;
        }
        YearMonth month = YearMonth.from(rev.occurredAt().atZone(ZoneOffset.UTC).toLocalDate());
        Optional<SettlementRow> settlement =
                settlements.findSettlement(rev.country(), rev.contractId(), month.toString());
        if (settlement.isPresent() && FROZEN_SETTLEMENT.contains(settlement.get().status())) {
            return -appliedFeeUsd;
        }
        return 0;
    }

    private void recordSalesRefundIfNeeded(
            UUID useTxId, UUID applicationId, UUID auditionId, Long appliedFeeUsd, UUID actor) {
        List<RevenueRow> revenues = jdbc.query("""
                SELECT crm_agency_id, branch_id, attributed_country, contract_id, contract_version_id,
                       cash_mapping_policy, confirmation_state, occurred_at
                FROM revenue_attributions
                WHERE credit_transaction_id = ? AND line_kind = 'REVENUE' AND recognition = 'SALES'
                """, (rs, n) -> new RevenueRow(
                rs.getObject("crm_agency_id", UUID.class),
                rs.getObject("branch_id", UUID.class),
                rs.getString("attributed_country"),
                rs.getObject("contract_id", UUID.class),
                rs.getObject("contract_version_id", UUID.class),
                rs.getString("cash_mapping_policy"),
                rs.getString("confirmation_state"),
                rs.getTimestamp("occurred_at").toInstant()), useTxId);
        if (revenues.isEmpty()) {
            return;
        }
        RevenueRow rev = revenues.get(0);
        AttributionInsert refund = new AttributionInsert(
                UUID.randomUUID(),
                useTxId,
                null,
                "REFUND",
                AttributionPlanner.SALES,
                rev.agencyId(),
                rev.branchId(),
                rev.country(),
                auditionId,
                applicationId,
                Instant.now(),
                appliedFeeUsd,
                appliedFeeUsd,
                null,
                "REFUNDED",
                rev.contractId(),
                rev.contractVersionId(),
                rev.cashMappingPolicy(),
                rev.confirmationState(),
                "AUDITION_CANCEL_REFUND");
        try {
            settlements.insertAttribution(refund);
        } catch (DataIntegrityViolationException ignored) {
            return;
        }
        if (rev.contractId() != null && rev.country() != null && appliedFeeUsd != null && appliedFeeUsd > 0) {
            YearMonth month = YearMonth.from(rev.occurredAt().atZone(ZoneOffset.UTC).toLocalDate());
            Optional<SettlementRow> settlement =
                    settlements.findSettlement(rev.country(), rev.contractId(), month.toString());
            if (settlement.isPresent() && FROZEN_SETTLEMENT.contains(settlement.get().status())) {
                long delta = -appliedFeeUsd;
                settlements.insertAdjustment(UUID.randomUUID(), settlement.get().id(),
                        "audition_cancel:" + applicationId, delta, actor);
                UUID refundRowId = jdbc.queryForObject(
                        "SELECT id FROM application_refunds WHERE application_id = ?", UUID.class, applicationId);
                jdbc.update("""
                        INSERT INTO audition_cancel_settlement_adjustments
                            (id, application_refund_id, settlement_id, delta_base_usd, reason)
                        VALUES (?, ?, ?, ?, ?)
                        """, UUID.randomUUID(), refundRowId, settlement.get().id(), delta, "AUDITION_CANCEL");
            }
        }
    }

    private long refundPoints(UUID userId, UUID applicationId, String ledgerReason) {
        Long amount = jdbc.queryForObject("""
                SELECT ABS(amount) FROM point_entries
                WHERE user_id = ? AND kind = 'AUDITION_APPLY' AND reference_id = ? LIMIT 1
                """, Long.class, userId, applicationId);
        if (amount == null || amount == 0) {
            return 0;
        }
        PointWallet.Wallet wallet = pointWallet.lock(userId);
        boolean posted = pointWallet.post(
                userId,
                wallet,
                amount,
                "REFUND",
                ledgerReason,
                null,
                null,
                null,
                null,
                applicationId,
                "refund:application:" + applicationId,
                PointWallet.today());
        return posted ? amount : 0;
    }

    private void insertRestore(
            UUID applicationId,
            UUID useTxId,
            String bucket,
            long credits,
            UUID paymentOrderId,
            Long cashUsd,
            Instant occurredAt) {
        jdbc.update("""
                INSERT INTO application_credit_refund_restores
                    (id, application_id, usage_credit_transaction_id, bucket, credits, payment_order_id, cash_usd, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (application_id, bucket) DO NOTHING
                """, UUID.randomUUID(), applicationId, useTxId, bucket, credits, paymentOrderId, cashUsd,
                Timestamp.from(occurredAt));
    }

    private List<AllocRow> loadAllocations(UUID useTxId) {
        return jdbc.query("""
                SELECT a.bucket, a.credits, a.payable_usd, l.payment_order_id
                FROM credit_lot_allocations a
                JOIN credit_lots l ON l.id = a.lot_id
                WHERE a.usage_credit_transaction_id = ? AND a.status = 'ALLOCATED'
                """, (rs, n) -> new AllocRow(
                rs.getString("bucket"),
                rs.getLong("credits"),
                (Long) rs.getObject("payable_usd"),
                rs.getObject("payment_order_id", UUID.class)), useTxId);
    }

    private Optional<UseRow> findCreditUse(UUID userId, UUID auditionId) {
        List<UseRow> rows = jdbc.query("""
                SELECT id, COALESCE(applied_credit_quantity, ABS(amount)) AS credits, applied_fee_usd,
                       COALESCE(test_credit_amount, 0) AS test_credit_amount
                FROM credit_transactions
                WHERE user_id = ? AND type = 'USE' AND reason = ? AND reference_id = ?
                """, (rs, n) -> new UseRow(
                rs.getObject("id", UUID.class),
                rs.getLong("credits"),
                (Long) rs.getObject("applied_fee_usd"),
                rs.getLong("test_credit_amount")),
                userId, CreditPolicyKey.AUDITION_APPLY, auditionId.toString());
        return rows.stream().findFirst();
    }

    private boolean paidWithPoints(UUID applicationId) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS(
                    SELECT 1 FROM point_entries WHERE kind = 'AUDITION_APPLY' AND reference_id = ?
                )
                """, Boolean.class, applicationId);
        return Boolean.TRUE.equals(exists);
    }

    private void insertPending(UUID id, UUID applicationId, UUID auditionId, UUID initiatedBy, String refundReason) {
        jdbc.update("""
                INSERT INTO application_refunds (
                    id, application_id, audition_id, initiated_by_user_id, status, payment_rail,
                    credit_paid_restored, credit_free_restored, point_amount_restored, refund_reason)
                VALUES (?, ?, ?, ?, 'PENDING', 'NONE', 0, 0, 0, ?)
                """, id, applicationId, auditionId, initiatedBy, refundReason);
    }

    private Optional<RefundRow> findRefund(UUID applicationId) {
        List<RefundRow> rows = jdbc.query("""
                SELECT id, status FROM application_refunds WHERE application_id = ?
                """, (rs, n) -> new RefundRow(rs.getObject("id", UUID.class), rs.getString("status")), applicationId);
        return rows.stream().findFirst();
    }

    private void notifyApplicant(
            UUID applicationId, UUID auditionId, String cancelReason, RefundOutcome outcome) {
        UUID applicantId = jdbc.queryForObject(
                "SELECT applicant_id FROM applications WHERE id = ?", UUID.class, applicationId);
        String title = jdbc.queryForObject("SELECT title FROM auditions WHERE id = ?", String.class, auditionId);
        notifications.notify(
                applicantId,
                NOTIFICATION_TYPE,
                Map.of(
                        "auditionTitle", title == null ? "" : title,
                        "cancelReason", cancelReason == null ? "" : cancelReason,
                        "paidCredits", String.valueOf(outcome.paidCredits()),
                        "freeCredits", String.valueOf(outcome.freeCredits()),
                        "points", String.valueOf(outcome.points()),
                        "applicationId", applicationId.toString()),
                "/my/applications/" + applicationId,
                "audition-cancel-refund:" + applicationId);
    }

    /**
     * 유상 lot 복원 시 replay 순서 조정(선택). 0이면 즉시 사용 가능(무기한 정책과 동일). 달력 만료가 아님.
     */
    private Instant paidLotRestoreAt(Instant base) {
        int days = properties.getPaidLotExtensionDays();
        if (days <= 0) {
            return base;
        }
        return base.plusSeconds(days * 86_400L);
    }

    private static String truncate(String s) {
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    /**
     * 실행·미리보기 공통: lot replay 후 USE 트랜잭션의 PAID/FREE 분해.
     */
    private BucketSplit bucketSplitFromLedger(UseRow row) {
        lots.rebuild();
        List<AllocRow> allocations = loadAllocations(row.id());
        long paid = 0;
        long free = 0;
        if (allocations.isEmpty()) {
            free = row.credits();
        } else {
            for (AllocRow alloc : allocations) {
                if ("PAID".equals(alloc.bucket())) {
                    paid += alloc.credits();
                } else {
                    free += alloc.credits();
                }
            }
        }
        return new BucketSplit(paid, free, allocations);
    }

    private record BucketSplit(long paid, long free, List<AllocRow> allocations) {}

    private record RefundRow(UUID id, String status) {}
    private record UseRow(UUID id, long credits, Long appliedFeeUsd, long testCreditAmount) {}
    private record AllocRow(String bucket, long credits, Long payableUsd, UUID paymentOrderId) {}
    private record RefundOutcome(
            String rail, UUID creditTxId, UUID pointEntryId, long paidCredits, long freeCredits, long points) {}

    private record RevenueRow(
            UUID agencyId,
            UUID branchId,
            String country,
            UUID contractId,
            UUID contractVersionId,
            String cashMappingPolicy,
            String confirmationState,
            Instant occurredAt) {}
}