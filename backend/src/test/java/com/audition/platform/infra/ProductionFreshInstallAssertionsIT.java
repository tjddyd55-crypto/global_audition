package com.audition.platform.infra;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * P3: Flyway 적용 DB가 운영 전제(시드 관리자 비활성, MOCK/운영 가드, Dev 기본 정책 메모)를 만족하는지 고정한다.
 * 빈 DB 리허설 전체는 CI Postgres + SuperAdminProductionBootstrapIT · ProductionMockPaymentBlockIT 와 함께 본다.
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
class ProductionFreshInstallAssertionsIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private PaymentEnvironmentGuard paymentGuard;

    @Test
    void seedSuperAdminIsSuspendedAndNonAdmin() {
        TestDatabase.assertLocal();
        Map<String, Object> seed = jdbc.queryForMap(
                "SELECT role, account_status FROM users WHERE lower(email) = ?",
                SuperAdminBootstrapRunner.SEED_EMAIL);
        assertEquals("APPLICANT", seed.get("role"));
        assertEquals("SUSPENDED", seed.get("account_status"));
    }

    @Test
    void minorPolicyNotesMatchPostV72FlywayState() {
        TestDatabase.assertLocal();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT country_code, note FROM country_minor_policies WHERE note IS NOT NULL");
        assertFalse(rows.isEmpty());
        for (Map<String, Object> row : rows) {
            String country = String.valueOf(row.get("country_code"));
            String note = String.valueOf(row.get("note"));
            assertFalse(note.isBlank());
            if ("KR".equals(country)) {
                assertTrue(note.contains("한국 초기 기준"), () -> "KR note: " + note);
            } else if ("DEFAULT".equals(country)) {
                assertTrue(note.contains("Dev 기본값"), () -> "DEFAULT note: " + note);
            } else {
                assertTrue(note.contains("미확정") || note.contains("Dev 기본값"),
                        () -> "expected policy note for " + country + ": " + note);
            }
        }
    }

    @Test
    void productionContextBlocksMockPayments() {
        assertTrue(paymentGuard.production());
        assertFalse(paymentGuard.mockAllowed());
    }
}