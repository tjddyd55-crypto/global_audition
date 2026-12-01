package com.audition.platform.application.audition.cancel;

import com.audition.platform.application.credit.CreditPolicyKey;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.points.PointPolicies;
import com.audition.platform.application.org.JdbcOrgStore;
import com.audition.platform.application.round.AuditionManageAccess;
import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AuditionCancelService {

    private final AuditionRepository auditions;
    private final AuditionManageAccess access;
    private final ApplicationRefundService refunds;
    private final JdbcTemplate jdbc;
    private final CreditService credits;
    private final PointPolicies pointPolicies;
    private final JdbcOrgStore org;

    public AuditionCancelService(
            AuditionRepository auditions,
            AuditionManageAccess access,
            ApplicationRefundService refunds,
            JdbcTemplate jdbc,
            CreditService credits,
            PointPolicies pointPolicies,
            JdbcOrgStore org) {
        this.auditions = auditions;
        this.access = access;
        this.refunds = refunds;
        this.jdbc = jdbc;
        this.credits = credits;
        this.pointPolicies = pointPolicies;
        this.org = org;
    }

    @Transactional(readOnly = true)
    public AuditionCancelPreview preview(UUID auditionId) {
        Audition audition = access.requireManagedAudition(auditionId);
        if ("CANCELLED".equals(audition.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "AUDITION_ALREADY_CANCELLED");
        }
        List<ApplicationRow> apps = listApplications(auditionId);
        long creditPaid = 0;
        long creditFree = 0;
        long points = 0;
        int refundTargets = 0;
        for (ApplicationRow app : apps) {
            RefundEstimate est = estimate(app);
            if (est.refundable()) {
                refundTargets++;
                creditPaid += est.paidCredits();
                creditFree += est.freeCredits();
                points += est.points();
            }
        }
        return new AuditionCancelPreview(
                auditionId,
                apps.size(),
                refundTargets,
                creditPaid,
                creditFree,
                points,
                0L,
                audition.getTitle());
    }

    @Transactional
    public AuditionCancelResult cancel(UUID auditionId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CANCEL_REASON_REQUIRED");
        }
        if (reason.trim().length() > 2000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CANCEL_REASON_TOO_LONG");
        }
        UUID actor = SecurityUtils.getCurrentUserId();
        if (actor == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        Audition audition = access.requireManagedAudition(auditionId);
        if ("CANCELLED".equals(audition.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "AUDITION_ALREADY_CANCELLED");
        }
        audition.setStatus("CANCELLED");
        audition.setUpdatedAt(Instant.now());
        auditions.save(audition);
        jdbc.update("""
                UPDATE auditions SET cancelled_at = ?, cancelled_by_user_id = ?, cancel_reason = ?
                WHERE id = ?
                """, Timestamp.from(Instant.now()), actor, reason.trim(), auditionId);
        int succeeded = 0;
        int failed = 0;
        for (ApplicationRow app : listApplications(auditionId)) {
            try {
                refunds.refundApplication(app.id(), auditionId, actor, reason.trim());
                succeeded++;
            } catch (RuntimeException ex) {
                failed++;
            }
        }
        org.audit(UUID.randomUUID(), "AUDITION_CANCELLED", actor, null, "AUDITION", auditionId.toString(),
                "reason=" + reason.trim() + ";refunds_ok=" + succeeded + ";refunds_failed=" + failed);
        return new AuditionCancelResult(auditionId, succeeded, failed, reason.trim());
    }

    private RefundEstimate estimate(ApplicationRow app) {
        if (paidWithPoints(app.id())) {
            long pts = pointPolicies.settings().auditionCost();
            return new RefundEstimate(pts > 0, 0, 0, pts);
        }
        long feeCredits = creditsFromPolicy();
        if (feeCredits <= 0) {
            return new RefundEstimate(false, 0, 0, 0);
        }
        if (!hasCreditUse(app.applicantId(), app.auditionId())) {
            return new RefundEstimate(false, 0, 0, 0);
        }
        return new RefundEstimate(true, feeCredits, 0, 0);
    }

    private long creditsFromPolicy() {
        return credits.getPolicyPublicSnapshot(CreditPolicyKey.AUDITION_APPLY).getApplicationFeeCredits();
    }

    private boolean hasCreditUse(UUID userId, UUID auditionId) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS(
                    SELECT 1 FROM credit_transactions
                    WHERE user_id = ? AND reason = ? AND reference_id = ? AND type = 'USE'
                )
                """, Boolean.class, userId, CreditPolicyKey.AUDITION_APPLY, auditionId.toString());
        return Boolean.TRUE.equals(exists);
    }

    private boolean paidWithPoints(UUID applicationId) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM point_entries WHERE kind = 'AUDITION_APPLY' AND reference_id = ?)
                """, Boolean.class, applicationId);
        return Boolean.TRUE.equals(exists);
    }

    private List<ApplicationRow> listApplications(UUID auditionId) {
        return jdbc.query("""
                SELECT id, applicant_id, audition_id FROM applications WHERE audition_id = ?
                """, (rs, n) -> new ApplicationRow(
                rs.getObject("id", UUID.class),
                rs.getObject("applicant_id", UUID.class),
                rs.getObject("audition_id", UUID.class)), auditionId);
    }

    public record AuditionCancelPreview(
            UUID auditionId,
            int totalApplications,
            int refundTargets,
            long paidCredits,
            long freeCredits,
            long points,
            long settlementAdjustmentUsd,
            String auditionTitle) {}

    public record AuditionCancelResult(UUID auditionId, int refundsSucceeded, int refundsFailed, String reason) {}

    private record ApplicationRow(UUID id, UUID applicantId, UUID auditionId) {}

    private record RefundEstimate(boolean refundable, long paidCredits, long freeCredits, long points) {}
}