package com.audition.platform.application.audition.cancel;

import com.audition.platform.application.credit.CreditService;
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
    private final JdbcOrgStore org;

    public AuditionCancelService(
            AuditionRepository auditions,
            AuditionManageAccess access,
            ApplicationRefundService refunds,
            JdbcTemplate jdbc,
            JdbcOrgStore org) {
        this.auditions = auditions;
        this.access = access;
        this.refunds = refunds;
        this.jdbc = jdbc;
        this.org = org;
    }

    /** lot replay(rebuild)가 파생 allocation을 갱신하므로 read-only 트랜잭션 불가. */
    @Transactional
    public AuditionCancelPreview preview(UUID auditionId) {
        Audition audition = access.requireManagedAudition(auditionId);
        if ("CANCELLED".equals(audition.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "AUDITION_ALREADY_CANCELLED");
        }
        List<ApplicationRow> apps = listApplications(auditionId);
        long creditPaid = 0;
        long creditFree = 0;
        long points = 0;
        long settlementAdj = 0;
        int refundTargets = 0;
        for (ApplicationRow app : apps) {
            ApplicationRefundService.RefundEstimate est = refunds.estimateRefund(app.id(), auditionId);
            if (est.refundable()) {
                refundTargets++;
                creditPaid += est.paidCredits();
                creditFree += est.freeCredits();
                points += est.points();
                settlementAdj += est.settlementAdjustmentUsd();
            }
        }
        return new AuditionCancelPreview(
                auditionId,
                apps.size(),
                refundTargets,
                creditPaid,
                creditFree,
                points,
                settlementAdj,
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
}