package com.audition.platform.application.org;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcOrgStore implements OrgDirectory {

    private final JdbcTemplate jdbc;

    public JdbcOrgStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String roleOf(UUID userId) {
        List<String> rows = jdbc.query(
                "SELECT role FROM users WHERE id = ?",
                (rs, n) -> rs.getString("role"),
                userId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public String activeRepCountry(UUID userId) {
        return one("""
                SELECT country_code FROM country_admin_appointments
                WHERE user_id = ? AND status = 'ACTIVE'
                """, userId);
    }

    @Override
    public String activeStaffCountry(UUID userId) {
        return one("""
                SELECT country_code FROM country_staff_assignments
                WHERE user_id = ? AND status = 'ACTIVE'
                """, userId);
    }

    @Override
    public boolean staffHas(UUID userId, String countryCode, String permission) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM country_staff_assignments a
                JOIN country_staff_permissions p ON p.assignment_id = a.id
                WHERE a.user_id = ? AND a.country_code = ? AND a.status = 'ACTIVE' AND p.permission = ?
                """, Integer.class, userId, countryCode, permission);
        return count != null && count > 0;
    }

    @Override
    public boolean staffAssigned(UUID userId, String countryCode, UUID crmAgencyId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM country_staff_assignments a
                JOIN country_staff_agencies g ON g.assignment_id = a.id
                WHERE a.user_id = ? AND a.country_code = ? AND a.status = 'ACTIVE' AND g.crm_agency_id = ?
                """, Integer.class, userId, countryCode, crmAgencyId);
        return count != null && count > 0;
    }

    public boolean countryExists(String code) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM countries WHERE code = ?", Integer.class, code);
        return count != null && count > 0;
    }

    public void insertCountry(String code, String name, String status, String currency) {
        jdbc.update("""
                INSERT INTO countries (code, name, status, default_currency)
                VALUES (?, ?, ?, ?)
                """, code, name, status, currency);
    }

    public List<CountryRow> listCountries() {
        return jdbc.query("""
                SELECT c.code, c.name, c.status, c.default_currency, a.user_id, u.email AS rep_email
                FROM countries c
                LEFT JOIN country_admin_appointments a
                  ON a.country_code = c.code AND a.status = 'ACTIVE'
                LEFT JOIN users u ON u.id = a.user_id
                ORDER BY c.code
                """, (rs, n) -> new CountryRow(
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("status"),
                rs.getString("default_currency"),
                rs.getObject("user_id", UUID.class),
                rs.getString("rep_email")));
    }

    public Optional<UUID> activeAppointmentId(String countryCode) {
        List<UUID> rows = jdbc.query("""
                SELECT id FROM country_admin_appointments
                WHERE country_code = ? AND status = 'ACTIVE'
                """, (rs, n) -> rs.getObject("id", UUID.class), countryCode);
        return rows.stream().findFirst();
    }

    /** 국가의 현재 대표(국가 관리자) 사용자. 없으면 비어 있다. */
    public Optional<UUID> activeRepUser(String countryCode) {
        List<UUID> rows = jdbc.query("""
                SELECT ap.user_id FROM country_admin_appointments ap
                JOIN users u ON u.id = ap.user_id AND u.account_status = 'ACTIVE'
                WHERE btrim(ap.country_code) = ? AND ap.status = 'ACTIVE'
                """, (rs, n) -> rs.getObject("user_id", UUID.class), countryCode);
        return rows.stream().findFirst();
    }

    /** 활성 본사 최고 관리자. 국가 관리자가 없을 때 새 신청 알림 대상. */
    public List<UUID> activeHqUsers() {
        return jdbc.query("""
                SELECT id FROM users
                WHERE role IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN') AND account_status = 'ACTIVE'
                ORDER BY created_at
                LIMIT 20
                """, (rs, n) -> rs.getObject("id", UUID.class));
    }

    /** 이메일(대소문자 무시)로 활성 사용자 찾기. 본사 대표 임명에서만 쓴다. */
    public Optional<UUID> activeUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        List<UUID> rows = jdbc.query("""
                SELECT id FROM users WHERE lower(email) = lower(?) AND account_status = 'ACTIVE'
                """, (rs, n) -> rs.getObject("id", UUID.class), email.trim());
        return rows.stream().findFirst();
    }

    /**
     * 승인 취소(정지·반려) 뒤 기획사 운영 역할을 거둔다.
     * 다른 APPROVED 기획사에 연결돼 있으면 그대로 두고, 본사·국가 역할은 건드리지 않는다.
     */
    public void revokeAgencyRoleIfNoApprovedAgency(UUID userId) {
        if (userId == null) {
            return;
        }
        jdbc.update("""
                UPDATE users SET role = 'APPLICANT', updated_at = NOW()
                WHERE id = ? AND role IN ('AGENCY', 'AGENCY_ADMIN')
                  AND NOT EXISTS (
                    SELECT 1 FROM crm_agencies g
                    WHERE g.linked_user_id = users.id AND g.approval_state = 'APPROVED'
                  )
                """, userId);
    }

    public void endAppointment(UUID id, Instant endedAt, String reason, UUID successorId) {
        jdbc.update("""
                UPDATE country_admin_appointments
                SET status = 'ENDED', ended_at = ?, end_reason = ?, successor_appointment_id = ?
                WHERE id = ? AND status = 'ACTIVE'
                """, Timestamp.from(endedAt), reason, successorId, id);
    }

    public void insertAppointment(UUID id, String countryCode, UUID userId, UUID appointedBy, Instant at) {
        jdbc.update("""
                INSERT INTO country_admin_appointments
                    (id, country_code, user_id, status, appointed_by, appointed_at)
                VALUES (?, ?, ?, 'ACTIVE', ?, ?)
                """, id, countryCode, userId, appointedBy, Timestamp.from(at));
    }

    public List<AppointmentRow> appointmentHistory(String countryCode) {
        return jdbc.query("""
                SELECT id, user_id, status, appointed_at, ended_at, end_reason
                FROM country_admin_appointments
                WHERE country_code = ?
                ORDER BY appointed_at
                """, (rs, n) -> new AppointmentRow(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("status"),
                rs.getTimestamp("appointed_at").toInstant(),
                rs.getTimestamp("ended_at") == null ? null : rs.getTimestamp("ended_at").toInstant(),
                rs.getString("end_reason")), countryCode);
    }

    public void setRoleIfNotHq(UUID userId, String role) {
        jdbc.update("""
                UPDATE users SET role = ?, updated_at = NOW()
                WHERE id = ? AND role NOT IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN')
                """, role, userId);
    }

    public int activeAppointmentCount(UUID userId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM country_admin_appointments
                WHERE user_id = ? AND status = 'ACTIVE'
                """, Integer.class, userId);
        return count == null ? 0 : count;
    }

    public boolean permissionGrantable(String permission) {
        List<Boolean> rows = jdbc.query(
                "SELECT grantable_by_country_admin FROM country_permission_catalog WHERE permission = ?",
                (rs, n) -> rs.getBoolean(1),
                permission);
        return !rows.isEmpty() && Boolean.TRUE.equals(rows.get(0));
    }

    public Optional<UUID> activeStaffAssignment(String countryCode, UUID userId) {
        List<UUID> rows = jdbc.query("""
                SELECT id FROM country_staff_assignments
                WHERE country_code = ? AND user_id = ? AND status = 'ACTIVE'
                """, (rs, n) -> rs.getObject("id", UUID.class), countryCode, userId);
        return rows.stream().findFirst();
    }

    public void insertStaff(UUID id, String countryCode, UUID userId, UUID appointedBy, Instant at) {
        jdbc.update("""
                INSERT INTO country_staff_assignments
                    (id, country_code, user_id, status, appointed_by, appointed_at)
                VALUES (?, ?, ?, 'ACTIVE', ?, ?)
                """, id, countryCode, userId, appointedBy, Timestamp.from(at));
    }

    public List<StaffRow> listStaff(String countryCode) {
        return jdbc.query("""
                SELECT a.id, a.user_id, a.status, u.email, u.display_name, a.appointed_at, a.ended_at
                FROM country_staff_assignments a
                JOIN users u ON u.id = a.user_id
                WHERE a.country_code = ?
                ORDER BY a.appointed_at DESC
                """, (rs, n) -> new StaffRow(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("status"),
                rs.getString("email"),
                rs.getString("display_name"),
                rs.getTimestamp("appointed_at").toInstant(),
                rs.getTimestamp("ended_at") == null ? null : rs.getTimestamp("ended_at").toInstant()), countryCode);
    }

    public List<String> permissions(UUID assignmentId) {
        return jdbc.query("""
                SELECT permission FROM country_staff_permissions
                WHERE assignment_id = ? ORDER BY permission
                """, (rs, n) -> rs.getString(1), assignmentId);
    }

    public List<UUID> assignedAgencies(UUID assignmentId) {
        return jdbc.query("""
                SELECT crm_agency_id FROM country_staff_agencies WHERE assignment_id = ?
                """, (rs, n) -> rs.getObject(1, UUID.class), assignmentId);
    }

    public void endStaff(UUID assignmentId, Instant at) {
        jdbc.update("""
                UPDATE country_staff_assignments
                SET status = 'ENDED', ended_at = ?
                WHERE id = ? AND status = 'ACTIVE'
                """, Timestamp.from(at), assignmentId);
    }

    public int activeStaffCount(UUID userId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM country_staff_assignments
                WHERE user_id = ? AND status = 'ACTIVE'
                """, Integer.class, userId);
        return count == null ? 0 : count;
    }

    public void grantPermission(UUID assignmentId, String permission) {
        jdbc.update("""
                INSERT INTO country_staff_permissions (assignment_id, permission)
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """, assignmentId, permission);
    }

    public void audit(UUID id, String action, UUID actorId, String countryCode, String targetType, String targetId, String detail) {
        jdbc.update("""
                INSERT INTO country_org_audit
                    (id, action, actor_id, country_code, target_type, target_id, detail, actor_role)
                VALUES (?, ?, ?, ?, ?, ?, ?, (SELECT role FROM users WHERE id = ?))
                """, id, action, actorId, countryCode, targetType, targetId, detail, actorId);
    }

    private String one(String sql, UUID userId) {
        List<String> rows = jdbc.query(sql, (rs, n) -> rs.getString(1), userId);
        return rows.isEmpty() ? null : rows.get(0).trim();
    }

    public record CountryRow(String code, String name, String status, String currency, UUID representativeUserId,
                             String representativeEmail) {
    }

    public record StaffRow(
            UUID assignmentId,
            UUID userId,
            String status,
            String email,
            String displayName,
            Instant appointedAt,
            Instant endedAt) {
    }

    public record AppointmentRow(
            UUID id, UUID userId, String status, Instant appointedAt, Instant endedAt, String endReason) {
    }
}
