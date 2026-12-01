package com.audition.platform.application.audition.cancel;

import com.audition.platform.api.dto.CreateApplicationRequest;
import com.audition.platform.application.applications.ApplicationSubmitService;
import com.audition.platform.application.credit.CreditGrantReason;
import com.audition.platform.application.credit.CreditService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
})
class AuditionCancelRefundIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApplicationSubmitService submit;
    @Autowired private CreditService credits;
    @Autowired private AuditionCancelService cancelService;
    @Autowired private ApplicationRefundService refundService;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM application_credit_refund_restores WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM application_refunds WHERE application_id IN "
                + "(SELECT id FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test'))");
        jdbc.update("DELETE FROM applications WHERE applicant_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM auditions WHERE owner_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (SELECT id FROM users WHERE email LIKE '%@acr.test')");
        jdbc.update("DELETE FROM users WHERE email LIKE '%@acr.test'");
    }

    @Test
    void agencyCancelRefundsCreditsAndBlocksReapply() {
        UUID agency = user("agency", "AGENCY");
        UUID applicant = user("applicant", "APPLICANT");
        UUID audition = audition(agency);
        as(applicant, "APPLICANT");
        credits.grantCredits(applicant, 10, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        long before = credits.getBalance(applicant);
        var req = new CreateApplicationRequest();
        req.setAuditionId(audition);
        req.setName("Tester");
        req.setBirthDate("2000-01-01");
        req.setVideoUrl("https://example.com/v.mp4");
        var app = submit.submitApplication(req);
        assertTrue(before > credits.getBalance(applicant));
        as(agency, "AGENCY");
        cancelService.cancel(audition, "schedule conflict");
        as(applicant, "APPLICANT");
        assertEquals(before, credits.getBalance(applicant));
        assertEquals("SUCCEEDED", jdbc.queryForObject(
                "SELECT status FROM application_refunds WHERE application_id = ?", String.class, app.getId()));
        assertEquals("CANCELLED", jdbc.queryForObject("SELECT status FROM auditions WHERE id = ?", String.class, audition));
        var dup = new CreateApplicationRequest();
        dup.setAuditionId(audition);
        dup.setName("Tester2");
        dup.setBirthDate("2000-01-02");
        dup.setVideoUrl("https://example.com/v2.mp4");
        assertThrows(ResponseStatusException.class, () -> submit.submitApplication(dup));
        as(agency, "AGENCY");
        cancelService.cancel(audition, "again");
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM application_refunds WHERE application_id = ? AND status = 'SUCCEEDED'",
                Integer.class, app.getId()));
    }

    @Test
    void refundIsIdempotentPerApplication() {
        UUID agency = user("agency2", "AGENCY");
        UUID applicant = user("app2", "APPLICANT");
        UUID audition = audition(agency);
        as(applicant, "APPLICANT");
        credits.grantCredits(applicant, 5, CreditGrantReason.ADMIN_GRANT, "seed", null, "it");
        var req = new CreateApplicationRequest();
        req.setAuditionId(audition);
        req.setName("T");
        req.setBirthDate("1999-01-01");
        req.setVideoUrl("https://example.com/v.mp4");
        var app = submit.submitApplication(req);
        as(agency, "AGENCY");
        refundService.refundApplication(app.getId(), audition, agency, "test");
        long bal = credits.getBalance(applicant);
        refundService.refundApplication(app.getId(), audition, agency, "test");
        assertEquals(bal, credits.getBalance(applicant));
    }

    private static void as(UUID id, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private UUID user(String handle, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, country_code, birth_date)
                VALUES (?, ?, 'x', ?, ?, ?, ?, 'KR', '1990-01-01')
                """, id, handle + "@acr.test", role, handle, handle, handle);
        return id;
    }

    private UUID audition(UUID owner) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO auditions (id, owner_id, title, description, status, country_code, group_id, process_mode, agency_name)
                VALUES (?, ?, 'acr', '', 'OPEN', 'KR', ?, 'SINGLE', 'acr-agency')
                """, id, owner, UUID.randomUUID());
        return id;
    }
}