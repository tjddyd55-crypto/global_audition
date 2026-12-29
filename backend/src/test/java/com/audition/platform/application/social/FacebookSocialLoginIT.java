package com.audition.platform.application.social;

import com.audition.platform.api.FacebookDataDeletionController;
import com.audition.platform.api.dto.SocialLoginRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.youtube.oembed-check.enabled=false",
        "app.social-login.facebook-app-id=fb-app",
        "app.social-login.facebook-app-secret=fb-secret",
})
class FacebookSocialLoginIT {

    private static final String DOMAIN = "@facebook.social.test";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private SocialAccountStore store;
    @Autowired private SocialAuthService socialAuth;
    @Autowired private FacebookDataDeletionController deletionController;
    @Autowired private PasswordEncoder passwordEncoder;
    @MockBean private FacebookGraphApi graphApi;

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM facebook_data_deletion_requests WHERE facebook_user_id LIKE 'fb-it-%'");
        jdbc.update("DELETE FROM user_social_accounts WHERE provider_subject LIKE 'fb-it-%'");
        jdbc.update("DELETE FROM users WHERE email LIKE ?", "%" + DOMAIN);
    }

    @Test
    void linksFacebookIdentityAndAcceptsDeletionReauth() {
        UUID userId = insertUser("link");
        stubGraph("fb-it-link", "link" + DOMAIN);
        SocialLoginRequest request = login("EAA-link");
        socialAuth.login(request);
        assertTrue(store.linked(userId, SocialProvider.FACEBOOK, "fb-it-link"));
        socialAuth.requireLinkedIdentity(userId, request);
        store.unlink(SocialProvider.FACEBOOK, "fb-it-link");
        assertFalse(store.linked(userId, SocialProvider.FACEBOOK, "fb-it-link"));
    }

    @Test
    void dataDeletionCallbackUnlinksWithoutLeakingIdentity() {
        UUID userId = insertUser("erase");
        store.link(userId, new VerifiedSocialIdentity(
                SocialProvider.FACEBOOK, "fb-it-erase", "erase" + DOMAIN, true, false, "Erase"));
        String signed = FacebookSignedRequestTest.sign(
                "fb-secret", "{\"algorithm\":\"HMAC-SHA256\",\"user_id\":\"fb-it-erase\"}");
        Map<String, String> accepted = deletionController.accept(signed);
        assertTrue(accepted.get("confirmation_code").matches("[0-9a-f]{32}"));
        assertTrue(accepted.get("url").contains(accepted.get("confirmation_code")));
        assertFalse(store.linked(userId, SocialProvider.FACEBOOK, "fb-it-erase"));

        Map<String, String> status = deletionController.status(accepted.get("confirmation_code"));
        assertEquals("COMPLETED", status.get("status"));
        assertFalse(status.toString().contains("fb-it-erase"));
        assertFalse(status.toString().contains(DOMAIN));
    }

    @Test
    void dataDeletionRejectsInvalidSignature() {
        String signed = FacebookSignedRequestTest.sign(
                "wrong-secret", "{\"algorithm\":\"HMAC-SHA256\",\"user_id\":\"fb-it-erase\"}");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> deletionController.accept(signed));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    private void stubGraph(String userId, String email) {
        when(graphApi.debugToken("EAA-link")).thenReturn(new FacebookDebugToken(
                true, "fb-app", userId, Instant.now().plusSeconds(3600).getEpochSecond(), null));
        when(graphApi.fetchMe("EAA-link")).thenReturn(new FacebookProfile(userId, "Link User", email));
    }

    private SocialLoginRequest login(String token) {
        SocialLoginRequest request = new SocialLoginRequest();
        request.setProvider("FACEBOOK");
        request.setIdToken(token);
        return request;
    }

    private UUID insertUser(String nick) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, nickname, username, display_name, country_code,
                                   birth_date, account_status, created_at, updated_at)
                VALUES (?, ?, ?, 'APPLICANT', ?, ?, ?, 'KR', DATE '2000-01-01', 'ACTIVE', NOW(), NOW())
                """, id, nick + DOMAIN, passwordEncoder.encode("Passw0rd!"), nick, nick, nick);
        return id;
    }
}
