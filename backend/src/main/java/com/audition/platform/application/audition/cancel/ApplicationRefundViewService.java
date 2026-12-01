package com.audition.platform.application.audition.cancel;

import com.audition.platform.api.dto.ApplicationResponse;
import com.audition.platform.api.dto.me.ApplicationRefundViewFields;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

@Service
public class ApplicationRefundViewService {

    private final JdbcTemplate jdbc;

    public ApplicationRefundViewService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void enrich(UUID applicationId, UUID auditionId, ApplicationResponse response) {
        RefundViewPatch patch = loadPatch(applicationId, auditionId);
        response.setAuditionStatus(patch.getAuditionStatus());
        response.setAuditionCancelReason(patch.getAuditionCancelReason());
        response.setRefundStatus(patch.getRefundStatus());
        response.setRefundCompletedAt(patch.getRefundCompletedAt());
        response.setRefundPaidCredits(patch.getRefundPaidCredits());
        response.setRefundFreeCredits(patch.getRefundFreeCredits());
        response.setRefundPoints(patch.getRefundPoints());
    }

    public void enrichMe(UUID applicationId, UUID auditionId, ApplicationRefundViewFields target) {
        RefundViewPatch patch = loadPatch(applicationId, auditionId);
        target.setAuditionStatus(patch.getAuditionStatus());
        target.setAuditionCancelReason(patch.getAuditionCancelReason());
        target.setRefundStatus(patch.getRefundStatus());
        target.setRefundCompletedAt(patch.getRefundCompletedAt());
        target.setRefundPaidCredits(patch.getRefundPaidCredits());
        target.setRefundFreeCredits(patch.getRefundFreeCredits());
        target.setRefundPoints(patch.getRefundPoints());
    }

    private RefundViewPatch loadPatch(UUID applicationId, UUID auditionId) {
        RefundViewPatch patch = new RefundViewPatch();
        applyAudition(auditionId, patch);
        applyRefund(applicationId, patch);
        return patch;
    }

    private void applyAudition(UUID auditionId, ApplicationRefundViewFields target) {
        try {
            List<String> statuses = jdbc.query(
                    "SELECT status FROM auditions WHERE id = ?", (rs, n) -> rs.getString("status"), auditionId);
            if (statuses.isEmpty()) {
                return;
            }
            String auditionStatus = statuses.get(0);
            target.setAuditionStatus(auditionStatus);
            if ("CANCELLED".equals(auditionStatus)) {
                String reason = jdbc.queryForObject(
                        "SELECT cancel_reason FROM auditions WHERE id = ?", String.class, auditionId);
                target.setAuditionCancelReason(reason);
            }
        } catch (EmptyResultDataAccessException ignored) {
            // audition removed — omit cancel fields
        }
    }

    private void applyRefund(UUID applicationId, ApplicationRefundViewFields target) {
        var rows = jdbc.query("""
                SELECT status, completed_at, credit_paid_restored, credit_free_restored, point_amount_restored
                FROM application_refunds WHERE application_id = ?
                """, (rs, n) -> {
            RefundPatch patch = new RefundPatch();
            patch.status = rs.getString("status");
            Timestamp completed = rs.getTimestamp("completed_at");
            if (completed != null) {
                patch.completedAt = completed.toInstant();
            }
            patch.paid = rs.getLong("credit_paid_restored");
            patch.free = rs.getLong("credit_free_restored");
            patch.points = rs.getLong("point_amount_restored");
            return patch;
        }, applicationId);
        if (rows.isEmpty()) {
            return;
        }
        RefundPatch patch = rows.get(0);
        target.setRefundStatus(patch.status);
        target.setRefundCompletedAt(patch.completedAt);
        target.setRefundPaidCredits(patch.paid);
        target.setRefundFreeCredits(patch.free);
        target.setRefundPoints(patch.points);
    }

    private static final class RefundViewPatch extends ApplicationRefundViewFields {}

    private static final class RefundPatch {
        String status;
        java.time.Instant completedAt;
        long paid;
        long free;
        long points;
    }
}