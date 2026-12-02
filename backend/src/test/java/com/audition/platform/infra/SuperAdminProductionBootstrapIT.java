package com.audition.platform.infra;

import com.audition.platform.api.dto.LoginRequest;
import com.audition.platform.application.AuthService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * P0-A (지시문 2.3 #1~#5): 빈 DB 에 V1→최신이 적용된 상태에서 Railway Production 을 재현한다.
 * 공개된 V17 시드 관리자는 쓸 수 없고, 운영 관리자는 비밀 변수로 한 번만 만들어지며 재기동해도 바뀌지 않는다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.translation.queue.global-daily-billed-characters=80000",
        "app.translation.queue.global-monthly-billed-characters=2500000",
        "app.r2.private-access-key=prod-private-ak",
        "app.r2.private-secret-key=prod-private-sk",
        "app.r2.bucket=prod-public-test",
        "app.r2.private-bucket=prod-private-test",
        "RAILWAY_ENVIRONMENT_NAME=production",
})
class SuperAdminProductionBootstrapIT {

    private static final String ADMIN_EMAIL = "ops-admin@prod.bootstrap.it";
    private static final String ADMIN_PASSWORD = "it-only-" + UUID.randomUUID();

    @Autowired private JdbcTemplate jdbc;
    @Autowired private SuperAdminBootstrapRunner runner;
    @Autowired private AuthService auth;
    @Autowired private PasswordEncoder passwords;
    @Autowired private TransactionTemplate tx;

    private List<Map<String, Object>> parkedManaged = List.of();
    private Map<String, Object> parkedState;

    @BeforeEach
    void isolateManagedAccount() {
        TestDatabase.assertLocal();
        cleanup();
        // 다른 테스트가 남긴 부트스트랩 관리 계정이 있으면 잠시 표시를 떼어 두고 끝나면 되돌린다.
        parkedManaged = jdbc.queryForList("SELECT id, bootstrap_credential_version FROM users WHERE bootstrap_credential_version IS NOT NULL");
        jdbc.update("UPDATE users SET bootstrap_credential_version = NULL WHERE bootstrap_credential_version IS NOT NULL");
        List<Map<String, Object>> state = jdbc.queryForList("SELECT rotation_id_sha256, applied_at FROM super_admin_bootstrap_state WHERE id = 1");
        parkedState = state.isEmpty() ? null : state.get(0);
        jdbc.update("DELETE FROM super_admin_bootstrap_state");
    }

    @AfterEach
    void restore() {
        cleanup();
        jdbc.update("DELETE FROM super_admin_bootstrap_state");
        if (parkedState != null) {
            jdbc.update("INSERT INTO super_admin_bootstrap_state (id, rotation_id_sha256, applied_at) VALUES (1, ?, ?)",
                    parkedState.get("rotation_id_sha256"), parkedState.get("applied_at"));
        }
        for (Map<String, Object> row : parkedManaged) {
            jdbc.update("UPDATE users SET bootstrap_credential_version = ? WHERE id = ?",
                    row.get("bootstrap_credential_version"), row.get("id"));
        }
    }

    private void cleanup() {
        jdbc.update("DELETE FROM users WHERE email = ?", ADMIN_EMAIL);
    }

    /** #1 #2: 시드 계정은 비활성·비관리자이며, 공개된 초기 비밀번호로는 로그인할 수 없다. */
    @Test
    void publishedSeedAdministratorCannotLogIn() {
        Map<String, Object> seed = jdbc.queryForMap(
                "SELECT role, account_status, password_hash, recovery_code_hash FROM users WHERE lower(email) = ?",
                SuperAdminBootstrapRunner.SEED_EMAIL);
        assertEquals("APPLICANT", seed.get("role"));
        assertEquals("SUSPENDED", seed.get("account_status"));
        assertNull(seed.get("recovery_code_hash"));

        String published = SeedMigrationPassword.read();
        assertFalse(passwords.matches(published, (String) seed.get("password_hash")));
        ResponseStatusException denied = assertThrows(ResponseStatusException.class,
                () -> auth.login(login(SuperAdminBootstrapRunner.SEED_EMAIL, published)));
        assertEquals(401, denied.getStatusCode().value());

        for (String hash : jdbc.queryForList(
                "SELECT password_hash FROM users WHERE role IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN') AND account_status = 'ACTIVE'",
                String.class)) {
            assertFalse(hash.startsWith("$2") && passwords.matches(published, hash),
                    "no active administrator may use the published seed password");
        }
    }

    /** #3 #4 #5: 비밀 변수로 생성 → 로그인 성공, 재기동 시 중복·비밀번호 초기화·세션 무효화 없음. */
    @Test
    void productionAdministratorIsCreatedOnceAndSurvivesRestarts() {
        run(production(ADMIN_PASSWORD));
        Map<String, Object> created = admin();
        assertEquals("SUPER_ADMIN", created.get("role"));
        assertNotNull(created.get("bootstrap_credential_version"));
        assertNotNull(auth.login(login(ADMIN_EMAIL, ADMIN_PASSWORD)).getToken());

        // 재기동: 같은 변수, 그리고 비밀번호만 바뀐 변수(회전 ID 없음) 모두 아무것도 바꾸지 않는다.
        run(production(ADMIN_PASSWORD));
        run(production("changed-without-rotation-" + UUID.randomUUID()));
        Map<String, Object> after = admin();
        assertEquals(created.get("id"), after.get("id"));
        assertEquals(created.get("password_hash"), after.get("password_hash"));
        assertEquals(created.get("bootstrap_credential_version"), after.get("bootstrap_credential_version"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email = ?", Integer.class, ADMIN_EMAIL));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE bootstrap_credential_version IS NOT NULL", Integer.class));
        assertNotNull(auth.login(login(ADMIN_EMAIL, ADMIN_PASSWORD)).getToken());
    }

    @Test
    void explicitRotationReplacesCredentialsAndInvalidatesSessions() {
        run(production(ADMIN_PASSWORD).withProperty("BOOTSTRAP_SUPER_ADMIN_ROTATION_ID", "first"));
        Object version = admin().get("bootstrap_credential_version");
        String rotated = "rotated-" + UUID.randomUUID();
        run(production(rotated).withProperty("BOOTSTRAP_SUPER_ADMIN_ROTATION_ID", "second"));
        assertNotEquals(version, admin().get("bootstrap_credential_version"));
        assertThrows(ResponseStatusException.class, () -> auth.login(login(ADMIN_EMAIL, ADMIN_PASSWORD)));
        assertNotNull(auth.login(login(ADMIN_EMAIL, rotated)).getToken());
        String stored = jdbc.queryForObject("SELECT rotation_id_sha256 FROM super_admin_bootstrap_state WHERE id = 1", String.class);
        assertEquals(SuperAdminBootstrapRunner.sha256("second"), stored);
        assertNotEquals("second", stored);
    }

    private void run(MockEnvironment env) {
        tx.executeWithoutResult(status -> runner.applyConfiguration(env));
    }

    private Map<String, Object> admin() {
        return jdbc.queryForMap("SELECT id, role, password_hash, bootstrap_credential_version FROM users WHERE email = ?", ADMIN_EMAIL);
    }

    private static MockEnvironment production(String password) {
        return new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "production")
                .withProperty("BOOTSTRAP_SUPER_ADMIN_EMAIL", ADMIN_EMAIL)
                .withProperty("BOOTSTRAP_SUPER_ADMIN_PASSWORD", password);
    }

    private static LoginRequest login(String email, String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }
}
