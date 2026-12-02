package com.audition.platform.application.compliance;

import com.audition.platform.application.account.AccountDeletionService;
import com.audition.platform.application.safety.ContentSafetyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.youtube.oembed-check.enabled=false",
})
class StoreComplianceIT {

    private static final String DOMAIN = "@store.compliance.test";
    private static final String PASSWORD = "Passw0rd!";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private AccountDeletionService deletion;
    @Autowired private ContentSafetyService safety;
    @Autowired private PasswordEncoder passwordEncoder;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        String u = complianceTestUserIds();
        jdbc.update("DELETE FROM content_reports WHERE reporter_user_id IN " + u);
        jdbc.update("DELETE FROM user_blocks WHERE blocker_user_id IN " + u);
        jdbc.update("DELETE FROM account_deletion_audit WHERE user_id IN " + u);
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN " + u);
        jdbc.update("DELETE FROM user_credits WHERE user_id IN " + u);
        jdbc.update("DELETE FROM channel_video_comments WHERE user_id IN " + u);
        jdbc.update("DELETE FROM channel_videos WHERE owner_id IN " + u);
        jdbc.update("DELETE FROM channels WHERE owner_id IN " + u);
        jdbc.update("DELETE FROM users WHERE id IN " + u);
    }

    /** Active @store.compliance.test signups and rows anonymized by account-deletion tests. */
    private static String complianceTestUserIds() {
        return """
                (SELECT id FROM users WHERE email LIKE '%@store.compliance.test'
                UNION SELECT user_id FROM account_deletion_audit
                  WHERE detail_json::text LIKE '%@store.compliance.test%')
                """;
    }

    @Test
    void applicantDeletionAnonymizesAndBlocksLogin() {
        UUID victim = applicant("delA");
        UUID other = applicant("delB");
        as(victim, "ROLE_APPLICANT");
        assertTrue(deletion.eligibility(victim).allowed());
        deletion.deleteSelf(PASSWORD, true, "DELETE");
        String status = jdbc.queryForObject("SELECT account_status FROM users WHERE id = ?", String.class, victim);
        assertEquals("DELETED", status);
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, victim);
        assertTrue(email.contains("@deleted.invalid"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM applications WHERE applicant_id = ? AND applicant_name IS NOT NULL",
                Integer.class, victim));
        as(other, "ROLE_APPLICANT");
        assertTrue(deletion.eligibility(other).allowed());
    }

    @Test
    void applicantWithoutWalletRowCanCheckEligibilityAndDelete() {
        UUID user = applicantWithoutWallet("noWallet");
        as(user, "ROLE_APPLICANT");
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_credits WHERE user_id = ?", Integer.class, user));
        AccountDeletionService.Eligibility elig = deletion.eligibility(user);
        assertTrue(elig.allowed());
        assertEquals(0L, elig.creditBalance());
        assertFalse(elig.creditForfeitRequired());
        deletion.deleteSelf(PASSWORD, false, "DELETE");
        assertEquals("DELETED",
                jdbc.queryForObject("SELECT account_status FROM users WHERE id = ?", String.class, user));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions WHERE user_id = ? AND reason = 'ACCOUNT_DELETION_FORFEIT'",
                Integer.class, user));
    }

    @Test
    void superAdminCannotSelfDelete() {
        UUID admin = applicant("delAdmin");
        jdbc.update("UPDATE users SET role = 'SUPER_ADMIN' WHERE id = ?", admin);
        as(admin, "ROLE_SUPER_ADMIN");
        assertFalse(deletion.eligibility(admin).allowed());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> deletion.deleteSelf(PASSWORD, true, "DELETE")).getStatusCode());
    }

    @Test
    void contentReportAndBlockHideFromViewer() {
        UUID owner = applicant("ugcA");
        UUID viewer = applicant("ugcB");
        UUID videoId = video(owner);
        UUID commentId = comment(videoId, owner);
        as(viewer, "ROLE_APPLICANT");
        UUID reportId = safety.reportContent("CHANNEL_VIDEO_COMMENT", commentId, "SPAM", "test", true);
        assertNotNull(reportId);
        assertTrue(safety.viewerBlocks(viewer, owner));
    }

    private UUID applicantWithoutWallet(String nick) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, nickname, username, display_name, country_code,
                                   birth_date, account_status, created_at, updated_at)
                VALUES (?, ?, ?, 'APPLICANT', ?, ?, ?, 'KR', ?, 'ACTIVE', NOW(), NOW())
                """, id, nick + DOMAIN, passwordEncoder.encode(PASSWORD), nick, nick, nick, LocalDate.of(2000, 1, 1));
        return id;
    }

    private UUID applicant(String nick) {
        UUID id = applicantWithoutWallet(nick);
        jdbc.update("INSERT INTO user_credits (user_id, balance, updated_at) VALUES (?, 0, NOW()) ON CONFLICT DO NOTHING", id);
        return id;
    }

    private UUID video(UUID owner) {
        UUID channelId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO channels (id, owner_id, name, created_at, updated_at)
                VALUES (?, ?, 'ch', NOW(), NOW())
                ON CONFLICT DO NOTHING
                """, channelId, owner);
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO channel_videos (id, owner_id, channel_id, title, video_url, visibility, created_at, updated_at)
                VALUES (?, ?, ?, 't', 'https://www.youtube.com/watch?v=dQw4w9WgXcQ', 'PUBLIC', NOW(), NOW())
                """, id, owner, channelId);
        jdbc.update("UPDATE users SET is_channel_public = TRUE WHERE id = ?", owner);
        return id;
    }

    private UUID comment(UUID videoId, UUID userId) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO channel_video_comments (id, video_id, user_id, body, created_at)
                VALUES (?, ?, ?, 'hello', NOW())
                """, id, videoId, userId);
        return id;
    }

    private void as(UUID userId, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority(role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}