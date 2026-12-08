package com.audition.platform.application.applications;

import com.audition.platform.application.audition.cancel.ApplicationRefundProperties;
import com.audition.platform.application.audition.cancel.ApplicationRefundService;
import com.audition.platform.application.org.JdbcOrgStore;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 지원자 자발 철회(t268u). 언제든 철회할 수 있다.
 * 모집 마감일(오디션 시간대 기준, 마감일 당일 포함)까지 철회하면 결제 수단 그대로 전액 반환(포인트→포인트, 크레딧→크레딧),
 * 마감일이 지난 뒤 철회하면 반환하지 않는다. 판정은 서버에서만 한다. 지원서당 1회(멱등)이며 반환도 1회뿐이다.
 * 철회는 결제가 아니므로 보호자 동의 등 미성년 규칙을 새로 요구하지 않고, 기존 규칙도 우회하지 않는다.
 */
@Service
public class ApplicationWithdrawalService {

    public record Preview(UUID applicationId, String status, boolean alreadyWithdrawn, boolean refundEligible,
                          String rail, long points, long paidCredits, long freeCredits,
                          Instant deadlineAt, String deadlineDate, String auditionZone) {}

    public record Result(UUID applicationId, String status, boolean refunded, String rail,
                         long points, long paidCredits, long freeCredits, Instant withdrawnAt) {}

    /** 오디션 국가의 기본 시간대(기획사 시간대가 비어 있을 때). */
    private static final Map<String, String> COUNTRY_ZONES = Map.ofEntries(
            Map.entry("KR", "Asia/Seoul"), Map.entry("JP", "Asia/Tokyo"), Map.entry("MN", "Asia/Ulaanbaatar"),
            Map.entry("KH", "Asia/Phnom_Penh"), Map.entry("UZ", "Asia/Tashkent"), Map.entry("CN", "Asia/Shanghai"),
            Map.entry("TW", "Asia/Taipei"), Map.entry("VN", "Asia/Ho_Chi_Minh"), Map.entry("TH", "Asia/Bangkok"),
            Map.entry("PH", "Asia/Manila"), Map.entry("ID", "Asia/Jakarta"), Map.entry("KZ", "Asia/Almaty"));

    private final JdbcTemplate jdbc;
    private final ApplicationRefundService refunds;
    private final ApplicationRefundProperties properties;
    private final JdbcOrgStore org;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public ApplicationWithdrawalService(JdbcTemplate jdbc, ApplicationRefundService refunds,
                                        ApplicationRefundProperties properties, JdbcOrgStore org) {
        this(jdbc, refunds, properties, org, Clock.systemUTC());
    }

    ApplicationWithdrawalService(JdbcTemplate jdbc, ApplicationRefundService refunds,
                                 ApplicationRefundProperties properties, JdbcOrgStore org, Clock clock) {
        this.jdbc = jdbc;
        this.refunds = refunds;
        this.properties = properties;
        this.org = org;
        this.clock = clock;
    }

    /** 마감일 당일(오디션 시간대)까지 반환. 마감이 없으면 모집 중(OPEN)일 때만 반환. */
    static boolean refundEligible(Instant now, Instant deadlineAt, ZoneId zone, String auditionStatus) {
        if ("CANCELLED".equals(auditionStatus)) return false;
        if (deadlineAt == null) return "OPEN".equals(auditionStatus);
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate deadlineDay = deadlineAt.atZone(zone).toLocalDate();
        return !today.isAfter(deadlineDay);
    }

    static ZoneId auditionZone(String ownerTimezone, String countryCode) {
        for (String candidate : new String[] {ownerTimezone,
                countryCode == null ? null : COUNTRY_ZONES.get(countryCode.trim().toUpperCase(Locale.ROOT))}) {
            if (candidate == null || candidate.isBlank()) continue;
            try {
                return ZoneId.of(candidate.trim());
            } catch (DateTimeException ignored) {
                // 다음 후보
            }
        }
        return ZoneOffset.UTC;
    }

    private record Row(UUID applicationId, UUID auditionId, UUID applicantId, String status,
                       Instant deadlineAt, String auditionStatus, ZoneId zone) {}

    /** 지원 전 안내용 공개 정책: 모집 마감일(오디션 시간대 기준 날짜)과 마감일까지 반환 여부. */
    public record PublicPolicy(UUID auditionId, String deadlineDate, String auditionZone, boolean refundUntilDeadline) {}

    public PublicPolicy publicPolicy(UUID auditionId) {
        List<PublicPolicy> rows = jdbc.query("""
                SELECT au.deadline_at, ou.timezone AS owner_tz, au.country_code
                FROM auditions au
                LEFT JOIN users ou ON ou.id = au.owner_id
                WHERE au.id = ?
                """, (rs, n) -> {
            ZoneId zone = auditionZone(rs.getString("owner_tz"), rs.getString("country_code"));
            Timestamp d = rs.getTimestamp("deadline_at");
            return new PublicPolicy(auditionId, d == null ? null : d.toInstant().atZone(zone).toLocalDate().toString(),
                    zone.getId(), properties.isWithdrawalRefundUntilDeadline());
        }, auditionId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "AUDITION_NOT_FOUND");
        return rows.get(0);
    }

    private Row load(UUID applicationId, boolean lock) {
        List<Row> rows = jdbc.query("""
                SELECT a.id, a.audition_id, a.applicant_id, a.status, au.deadline_at, au.status AS audition_status,
                       ou.timezone AS owner_tz, au.country_code
                FROM applications a
                JOIN auditions au ON au.id = a.audition_id
                LEFT JOIN users ou ON ou.id = au.owner_id
                WHERE a.id = ?
                """ + (lock ? " FOR UPDATE OF a" : ""), (rs, n) -> new Row(
                rs.getObject("id", UUID.class), rs.getObject("audition_id", UUID.class),
                rs.getObject("applicant_id", UUID.class), rs.getString("status"),
                rs.getTimestamp("deadline_at") == null ? null : rs.getTimestamp("deadline_at").toInstant(),
                rs.getString("audition_status"), auditionZone(rs.getString("owner_tz"), rs.getString("country_code"))),
                applicationId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND");
        return rows.get(0);
    }

    private static UUID requireUser() {
        UUID me = SecurityUtils.getCurrentUserId();
        if (me == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        return me;
    }

    private static void requireOwner(Row row, UUID me) {
        if (!row.applicantId().equals(me)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND");
    }

    private boolean eligibleNow(Row row) {
        if (!properties.isWithdrawalRefundUntilDeadline()) return false;
        if (refundAlreadyExists(row.applicationId())) return false;
        return refundEligible(clock.instant(), row.deadlineAt(), row.zone(), row.auditionStatus());
    }

    private boolean refundAlreadyExists(UUID applicationId) {
        Boolean b = jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM application_refunds WHERE application_id = ? AND status = 'SUCCEEDED')",
                Boolean.class, applicationId);
        return Boolean.TRUE.equals(b);
    }

    @Transactional(readOnly = true)
    public Preview preview(UUID applicationId) {
        UUID me = requireUser();
        Row row = load(applicationId, false);
        requireOwner(row, me);
        boolean withdrawn = "WITHDRAWN".equals(row.status());
        boolean eligible = !withdrawn && eligibleNow(row);
        ApplicationRefundService.RefundEstimate est = refunds.estimateRefund(applicationId, row.auditionId());
        String rail = est.points() > 0 ? "POINT" : (est.paidCredits() + est.freeCredits() > 0 ? "CREDIT" : "NONE");
        return new Preview(applicationId, row.status(), withdrawn, eligible && !"NONE".equals(rail), rail,
                est.points(), est.paidCredits(), est.freeCredits(), row.deadlineAt(),
                row.deadlineAt() == null ? null : row.deadlineAt().atZone(row.zone()).toLocalDate().toString(),
                row.zone().getId());
    }

    @Transactional
    public Result withdraw(UUID applicationId) {
        UUID me = requireUser();
        Row row = load(applicationId, true);
        requireOwner(row, me);
        if ("WITHDRAWN".equals(row.status())) {
            return existingResult(applicationId);
        }
        boolean eligible = eligibleNow(row);
        Instant now = clock.instant();
        int inserted = jdbc.update("""
                INSERT INTO application_withdrawals
                    (application_id, audition_id, applicant_id, previous_status, refund_eligible, deadline_at, audition_zone, withdrawn_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (application_id) DO NOTHING
                """, applicationId, row.auditionId(), me, row.status(), eligible,
                row.deadlineAt() == null ? null : Timestamp.from(row.deadlineAt()), row.zone().getId(), Timestamp.from(now));
        if (inserted == 0) {
            return existingResult(applicationId);
        }
        jdbc.update("UPDATE applications SET status = 'WITHDRAWN', updated_at = NOW() WHERE id = ?", applicationId);
        org.audit(UUID.randomUUID(), "APPLICATION_WITHDRAWN", me, null, "APPLICATION", applicationId.toString(),
                "audition=" + row.auditionId() + " previous=" + row.status() + " refundEligible=" + eligible
                        + " zone=" + row.zone().getId());
        if (eligible) {
            refunds.refundApplication(applicationId, row.auditionId(), me, null,
                    ApplicationRefundService.REASON_APPLICANT_WITHDRAWAL);
        }
        return existingResult(applicationId);
    }

    private Result existingResult(UUID applicationId) {
        return jdbc.query("""
                SELECT w.withdrawn_at, a.status,
                       COALESCE(r.status = 'SUCCEEDED' AND r.refund_reason = 'APPLICANT_WITHDRAWAL', false) AS refunded,
                       COALESCE(r.payment_rail, 'NONE') AS rail, COALESCE(r.point_amount_restored, 0) AS pts,
                       COALESCE(r.credit_paid_restored, 0) AS paid, COALESCE(r.credit_free_restored, 0) AS free
                FROM application_withdrawals w
                JOIN applications a ON a.id = w.application_id
                LEFT JOIN application_refunds r ON r.application_id = w.application_id
                WHERE w.application_id = ?
                """, (rs, n) -> {
            boolean refunded = rs.getBoolean("refunded");
            return new Result(applicationId, rs.getString("status"), refunded, refunded ? rs.getString("rail") : "NONE",
                    refunded ? rs.getLong("pts") : 0, refunded ? rs.getLong("paid") : 0, refunded ? rs.getLong("free") : 0,
                    rs.getTimestamp("withdrawn_at").toInstant());
        }, applicationId).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "WITHDRAWAL_STATE_INVALID"));
    }
}
