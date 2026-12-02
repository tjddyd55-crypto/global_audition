package com.audition.platform.application.org;

import com.audition.platform.application.org.JdbcCrmStore.AgencyRow;
import com.audition.platform.domain.user.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 국가 관리자 최종 승인 + 본사 덮어쓰기 + 정지/반려 시 역할 회수 + 알림.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
})
class AgencyCountryApprovalIT {

    private static final String HOME = "QV";
    private static final String OTHER = "QW";
    private static final String DOMAIN = "@agency.approval.test";

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private CountryOrgService countries;
    @Autowired
    private CrmService crm;
    @Autowired
    private AgencySignupService signup;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM user_notifications WHERE user_id IN (SELECT id FROM users WHERE email LIKE ?)", "%" + DOMAIN);
        jdbc.update("DELETE FROM crm_approval_events WHERE crm_agency_id IN (SELECT id FROM crm_agencies WHERE country_code IN (?, ?))", HOME, OTHER);
        jdbc.update("DELETE FROM crm_stage_events WHERE crm_agency_id IN (SELECT id FROM crm_agencies WHERE country_code IN (?, ?))", HOME, OTHER);
        jdbc.update("DELETE FROM country_staff_agencies WHERE crm_agency_id IN (SELECT id FROM crm_agencies WHERE country_code IN (?, ?))", HOME, OTHER);
        jdbc.update("DELETE FROM crm_agencies WHERE country_code IN (?, ?)", HOME, OTHER);
        jdbc.update("DELETE FROM country_staff_permissions WHERE assignment_id IN (SELECT id FROM country_staff_assignments WHERE country_code IN (?, ?))", HOME, OTHER);
        jdbc.update("DELETE FROM country_staff_assignments WHERE country_code IN (?, ?)", HOME, OTHER);
        jdbc.update("DELETE FROM country_admin_appointments WHERE country_code IN (?, ?)", HOME, OTHER);
        jdbc.update("DELETE FROM country_org_audit WHERE country_code IN (?, ?)", HOME, OTHER);
        jdbc.update("DELETE FROM users WHERE email LIKE ?", "%" + DOMAIN);
        jdbc.update("DELETE FROM countries WHERE code IN (?, ?)", HOME, OTHER);
    }

    @Test
    void countryAdminFinalApprovalHqOverrideAndRevocation() {
        UUID hq = insertUser("SUPER_ADMIN");
        UUID homeRep = insertUser("USER");
        UUID otherRep = insertUser("USER");
        UUID staff = insertUser("USER");
        asUser(hq);
        countries.createCountry(HOME, "Approval Home", "USD");
        countries.createCountry(OTHER, "Approval Other", "USD");
        // 이메일로 대표 임명
        countries.appointRepresentative(HOME, null, emailOf(homeRep).toUpperCase(), null);
        countries.appointRepresentative(OTHER, otherRep, null);
        assertEquals("COUNTRY_ADMIN", role(homeRep));
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> countries.appointRepresentative(HOME, null, "nobody" + DOMAIN, null)).getStatusCode().value());
        asUser(homeRep);
        countries.addStaff(HOME, staff, List.of(OrgRoles.PERM_CRM_READ, OrgRoles.PERM_AGENCY_REVIEW));

        // 공개 가입 신청 → 그 나라 국가 관리자에게 새 신청 알림
        UUID applicant = insertUser("APPLICANT");
        AgencyRow first = openApplication(applicant, "First Agency");
        assertEquals(AgencyApproval.PENDING, first.approvalState());
        assertEquals(1, notifications(homeRep, AgencyApplicationNotifier.NEW));
        assertEquals(0, notifications(otherRep, AgencyApplicationNotifier.NEW));

        // 다른 나라 국가 관리자는 보거나 결정할 수 없다
        asUser(otherRep);
        assertEquals("COUNTRY_SCOPE_DENIED", assertThrows(ResponseStatusException.class, () -> crm.list(HOME)).getReason());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> crm.decide(first.id(), AgencyApproval.COUNTRY_APPROVE, "x", null, HOME)).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> crm.decide(first.id(), AgencyApproval.COUNTRY_APPROVE, "x", null)).getStatusCode().value());

        // 직원은 최종 승인 불가(배정 후에도)
        asUser(homeRep);
        countries.assignAgency(HOME, staff, first.id());
        asUser(staff);
        assertEquals("COUNTRY_ADMIN_APPROVAL_REQUIRED", assertThrows(ResponseStatusException.class,
                () -> crm.decide(first.id(), AgencyApproval.COUNTRY_APPROVE, "x", null, HOME)).getReason());

        // 국가 관리자 보완 요청 → 신청자 알림(사유 포함)
        asUser(homeRep);
        crm.decide(first.id(), AgencyApproval.SUPPLEMENT, "사업자등록증을 올려 주세요", null, HOME);
        assertEquals(1, notifications(applicant, AgencyApplicationNotifier.SUPPLEMENT));
        assertEquals(AgencyApproval.PENDING, crm.list(HOME).get(0).approvalState());

        // 국가 관리자가 바로 최종 승인 → AGENCY 역할, 승인 알림, 이력에 국가 관리자
        AgencyRow approved = crm.decide(first.id(), AgencyApproval.COUNTRY_APPROVE, "서류 확인", null, HOME);
        assertEquals(AgencyApproval.APPROVED, approved.approvalState());
        assertEquals("ACTIVE", approved.stage());
        assertEquals("AGENCY", role(applicant));
        assertEquals(1, notifications(applicant, AgencyApplicationNotifier.APPROVED));
        var history = crm.approvalHistory(first.id());
        var last = history.get(history.size() - 1);
        assertEquals(AgencyApproval.COUNTRY_APPROVE, last.action());
        assertEquals(homeRep, last.actorId());
        assertEquals("COUNTRY_ADMIN", last.actorRole());
        assertEquals(1L, jdbc.queryForObject("""
                SELECT COUNT(*) FROM country_org_audit WHERE actor_id = ? AND actor_role = 'COUNTRY_ADMIN'
                   AND action = 'CRM_APPROVAL_COUNTRY_APPROVE' AND target_id = ?
                """, Long.class, homeRep, first.id().toString()));
        // 결정된 신청은 국가가 다시 바꾸지 못한다. 정지는 본사만.
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> crm.decide(first.id(), AgencyApproval.COUNTRY_REJECT, "x", null, HOME)).getStatusCode().value());
        assertEquals(403, assertThrows(ResponseStatusException.class,
                () -> crm.decide(first.id(), AgencyApproval.SUSPEND, "x", null)).getStatusCode().value());

        // 본사 정지 → 역할 회수 + 알림, 본사 재승인 → 역할 복구, 본사 반려(덮어쓰기) → 역할 회수
        asUser(hq);
        crm.decide(first.id(), AgencyApproval.SUSPEND, "점검", null);
        assertEquals("APPLICANT", role(applicant));
        assertEquals(1, notifications(applicant, AgencyApplicationNotifier.SUSPENDED));
        crm.decide(first.id(), AgencyApproval.HQ_APPROVE, "복구", null);
        assertEquals("AGENCY", role(applicant));
        crm.decide(first.id(), AgencyApproval.HQ_REJECT, "본사 반려", null);
        assertEquals("APPLICANT", role(applicant));
        assertEquals(1, notifications(applicant, AgencyApplicationNotifier.REJECTED));

        // 본사는 국가 단계 없이 바로 승인(덮어쓰기) 가능, 본사 전체 대기 목록에 국가 무관하게 보인다
        UUID second = insertUser("APPLICANT");
        AgencyRow other = openApplication(second, "Other Agency", OTHER);
        assertTrue(crm.hqQueue(List.of()).stream().anyMatch(row -> row.id().equals(other.id())));
        assertFalse(crm.hqQueue(List.of()).stream().anyMatch(row -> row.id().equals(first.id())));
        assertTrue(crm.hqQueue(List.of("ALL")).stream().anyMatch(row -> row.id().equals(first.id())));
        crm.decide(other.id(), AgencyApproval.HQ_APPROVE, "본사 직권 승인", null);
        assertEquals("AGENCY", role(second));
        asUser(homeRep);
        assertEquals("HQ_ONLY", assertThrows(ResponseStatusException.class, () -> crm.hqQueue(List.of())).getReason());

        // 국가 관리자 반려 → 역할 없음(원래 APPLICANT), 반려 알림
        UUID third = insertUser("APPLICANT");
        AgencyRow rejected = openApplication(third, "Rejected Agency");
        crm.decide(rejected.id(), AgencyApproval.COUNTRY_REJECT, "요건 미충족", null, HOME);
        assertEquals("APPLICANT", role(third));
        assertEquals(1, notifications(third, AgencyApplicationNotifier.REJECTED));
    }

    @Test
    void newApplicationFallsBackToHqWhenCountryHasNoAdmin() {
        UUID hq = insertUser("SUPER_ADMIN");
        asUser(hq);
        countries.createCountry(HOME, "Approval Home", "USD");
        UUID applicant = insertUser("APPLICANT");
        openApplication(applicant, "Lonely Agency");
        assertEquals(1, notifications(hq, AgencyApplicationNotifier.NEW));
    }

    @Test
    void suspendKeepsRoleWhenAnotherApprovedAgencyIsLinked() {
        UUID hq = insertUser("SUPER_ADMIN");
        UUID rep = insertUser("USER");
        asUser(hq);
        countries.createCountry(HOME, "Approval Home", "USD");
        countries.appointRepresentative(HOME, rep, null);
        UUID owner = insertUser("APPLICANT");
        AgencyRow a = openApplication(owner, "Agency A");
        AgencyRow b = openApplication(owner, "Agency B");
        asUser(rep);
        crm.decide(a.id(), AgencyApproval.COUNTRY_APPROVE, null, null, HOME);
        crm.decide(b.id(), AgencyApproval.COUNTRY_APPROVE, null, null, HOME);
        asUser(hq);
        crm.decide(a.id(), AgencyApproval.SUSPEND, null, null);
        assertEquals("AGENCY", role(owner));
        crm.decide(b.id(), AgencyApproval.SUSPEND, null, null);
        assertEquals("APPLICANT", role(owner));
    }

    private AgencyRow openApplication(UUID userId, String name) {
        return openApplication(userId, name, HOME);
    }

    private AgencyRow openApplication(UUID userId, String name, String country) {
        User user = new User();
        user.setId(userId);
        user.setEmail(emailOf(userId));
        user.setNickname("n" + userId.toString().substring(0, 8));
        signup.openApplication(user, "AGENCY", AgencySignupProfile.fromSignup(
                country, name, name + " Legal", null, "BR-1", "Rep", null, null, null, "City", null, null, null, null));
        List<UUID> ids = jdbc.queryForList(
                "SELECT id FROM crm_agencies WHERE linked_user_id = ? AND display_name = ?", UUID.class, userId, name);
        return jdbc.query("SELECT id FROM crm_agencies WHERE id = ?", (rs, n) -> rs.getObject("id", UUID.class), ids.get(0))
                .stream().findFirst().flatMap(id -> new JdbcCrmStore(jdbc).find(id)).orElseThrow();
    }

    private int notifications(UUID userId, String type) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_notifications WHERE user_id = ? AND notification_type = ?", Integer.class, userId, type);
        return count == null ? 0 : count;
    }

    private String role(UUID userId) {
        return jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, userId);
    }

    private String emailOf(UUID id) {
        return "u" + id.toString().replace("-", "").substring(0, 12) + DOMAIN;
    }

    private UUID insertUser(String role) {
        UUID id = UUID.randomUUID();
        String handle = "u" + id.toString().replace("-", "").substring(0, 12);
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname)
                VALUES (?, ?, 'x', ?, ?, ?, ?)
                """, id, handle + DOMAIN, role, handle, handle, handle);
        return id;
    }

    private static void asUser(UUID id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }
}
