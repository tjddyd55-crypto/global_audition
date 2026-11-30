package com.audition.platform.infra;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P3: CI에서 빈 Postgres DB에 Flyway V1→최신을 적용한다(공유 audition_ci 와 별도 DB).
 * 운영 재현 시 기대: 시드 관리자 비활성, 데모 auditions 없음, 멱등 재실행.
 */
class ProductionFlywayFreshInstallIT {

    @Test
    void emptyDatabaseMigratesFromV1ToLatestIdempotently() throws Exception {
        TestDatabase.assertLocal();
        String dbName = "audition_flyway_fresh_" + Long.toHexString(System.nanoTime());
        String adminUrl = postgresAdminUrl();
        createDatabase(adminUrl, dbName);
        String url = jdbcUrlForDatabase(dbName);
        try {
            Flyway flyway = Flyway.configure()
                    .dataSource(url, TestDatabase.USER, TestDatabase.PASSWORD)
                    .schemas("public")
                    .defaultSchema("public")
                    .locations("classpath:db/migration")
                    .baselineOnMigrate(true)
                    .baselineVersion("0")
                    .load();

            MigrateResult first = flyway.migrate();
            assertTrue(first.migrationsExecuted >= 80, () -> "migrations=" + first.migrationsExecuted);

            assertFreshInstallShape(url);
            MigrateResult second = flyway.migrate();
            assertEquals(0, second.migrationsExecuted, "second migrate must apply nothing");
        } finally {
            dropDatabase(adminUrl, dbName);
        }
    }

    private static void assertFreshInstallShape(String url) throws Exception {
        try (Connection c = DriverManager.getConnection(url, TestDatabase.USER, TestDatabase.PASSWORD);
                Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery(
                    "SELECT role, account_status FROM users WHERE lower(email) = '"
                            + SuperAdminBootstrapRunner.SEED_EMAIL.toLowerCase() + "'")) {
                assertTrue(rs.next(), "seed user row must exist");
                assertEquals("APPLICANT", rs.getString("role"));
                assertEquals("SUSPENDED", rs.getString("account_status"));
            }
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) AS c FROM auditions")) {
                rs.next();
                assertEquals(0, rs.getInt("c"));
            }
            try (ResultSet rs = st.executeQuery(
                    "SELECT version FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1")) {
                rs.next();
                int latestVersion = Integer.parseInt(rs.getString("version"));
                assertTrue(latestVersion >= 85, () -> "latest flyway version=" + latestVersion);
            }
        }
    }

    private static void createDatabase(String adminUrl, String dbName) throws Exception {
        String safe = dbName.replace("\"", "");
        try (Connection admin = DriverManager.getConnection(adminUrl, TestDatabase.USER, TestDatabase.PASSWORD);
                Statement st = admin.createStatement()) {
            st.executeUpdate("CREATE DATABASE \"" + safe + "\"");
        }
    }

    private static void dropDatabase(String adminUrl, String dbName) throws Exception {
        String safe = dbName.replace("\"", "");
        try (Connection admin = DriverManager.getConnection(adminUrl, TestDatabase.USER, TestDatabase.PASSWORD);
                Statement st = admin.createStatement()) {
            st.executeUpdate("DROP DATABASE IF EXISTS \"" + safe + "\" WITH (FORCE)");
        }
    }

    private static String postgresAdminUrl() {
        String base = TestDatabase.URL;
        int slash = base.lastIndexOf('/');
        if (slash < 0) {
            return "jdbc:postgresql://localhost:5432/postgres";
        }
        return base.substring(0, slash + 1) + "postgres";
    }

    private static String jdbcUrlForDatabase(String dbName) {
        String base = TestDatabase.URL;
        int slash = base.lastIndexOf('/');
        String safe = dbName.replace("\"", "");
        return (slash < 0 ? base : base.substring(0, slash + 1)) + safe;
    }
}