package com.audition.platform.infra;

import com.audition.platform.application.org.OrgRoles;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.lang.NonNull;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Configures the super administrator from Railway secret variables.
 *
 * <p>Development: keeps the configured login as the sole super administrator (unchanged behaviour).
 *
 * <p>Production: creates the administrator once when no bootstrap-managed account exists. Restarts
 * never change it. Credentials are replaced only when {@code BOOTSTRAP_SUPER_ADMIN_ROTATION_ID}
 * changes. Other administrators are never revoked and an existing member is never promoted.
 */
@Component
public class SuperAdminBootstrapRunner implements ApplicationListener<ApplicationReadyEvent> {
    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapRunner.class);
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    static final String SEED_EMAIL = "superadmin@audition.local";
    static final String SEED_MIGRATION = "db/migration/V17__seed_super_admin_user.sql";
    static final int PRODUCTION_MIN_PASSWORD_LENGTH = 12;
    private static final Pattern BCRYPT = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;

    public SuperAdminBootstrapRunner(UserRepository users, PasswordEncoder passwords, JdbcTemplate jdbc) {
        this.users = users;
        this.passwords = passwords;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void onApplicationEvent(@NonNull ApplicationReadyEvent event) {
        applyConfiguration(event.getApplicationContext().getEnvironment());
    }

    void applyConfiguration(Environment env) {
        String railway = env.getProperty("RAILWAY_ENVIRONMENT_NAME", "").strip();
        if ("production".equalsIgnoreCase(railway)) {
            applyProduction(env);
            return;
        }
        if (!"development".equalsIgnoreCase(railway)) return;
        String email = env.getProperty("BOOTSTRAP_SUPER_ADMIN_EMAIL", "").strip().toLowerCase(Locale.ROOT);
        String password = env.getProperty("BOOTSTRAP_SUPER_ADMIN_PASSWORD", "");
        if (email.isEmpty() && password.isEmpty()) return;
        if (!validEmail(email) || !validPassword(password)) {
            log.warn("[super-admin bootstrap] Configure a valid email and a password with at least 6 characters and at most 72 UTF-8 bytes.");
            return;
        }

        // A rolling deployment can briefly start several replicas with the same configuration.
        jdbc.execute("SELECT pg_advisory_xact_lock(18679, 80)");
        User target = users.findByEmail(email)
                .or(() -> users.findByBootstrapCredentialVersionIsNotNull()
                        .filter(user -> OrgRoles.hq(user.getRole())))
                .orElse(null);
        if (target != null && !"ACTIVE".equals(target.getAccountStatus())) {
            log.warn("[super-admin bootstrap] The configured administrator account is inactive. No roles were changed.");
            return;
        }

        int revoked = revokeOtherSuperAdmins(target == null ? null : target.getId());
        if (target == null) {
            create(email, password);
        } else {
            update(target, email, password);
        }
        log.info("[super-admin bootstrap] Exclusive Development administrator configured. Other privileged assignments removed: {}.", revoked);
    }

    private int revokeOtherSuperAdmins(UUID targetId) {
        // Clear the previous managed account's marker before assigning it to another account.
        return jdbc.update("""
                UPDATE users
                   SET role = CASE WHEN role IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN') THEN 'APPLICANT' ELSE role END,
                       bootstrap_credential_version = NULL,
                       updated_at = NOW()
                 WHERE id IS DISTINCT FROM CAST(? AS uuid)
                   AND (role IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN') OR bootstrap_credential_version IS NOT NULL)
                """, targetId);
    }

    private void update(User target, String email, String password) {
        boolean samePassword = target.getPasswordHash() != null && passwords.matches(password, target.getPasswordHash());
        if (OrgRoles.SUPER_ADMIN.equals(target.getRole()) && target.getBootstrapCredentialVersion() != null
                && email.equals(target.getEmail()) && samePassword) {
            return;
        }
        target.setRole(OrgRoles.SUPER_ADMIN);
        target.setEmail(email);
        if (!samePassword) target.setPasswordHash(passwords.encode(password));
        target.setRecoveryCodeHash(null);
        target.setRecoveryCodeLookup(null);
        target.setRecoveryCodeIssuedAt(null);
        target.setRecoveryFailedAttempts(0);
        target.setRecoveryLockedUntil(null);
        setNewVersion(target);
        users.save(target);
    }

    private void create(String email, String password) {
        String suffix;
        do {
            suffix = UUID.randomUUID().toString().substring(0, 8);
        } while (users.existsByUsername("superadmin_" + suffix) || users.existsByNicknameIgnoreCase("SuperAdmin_" + suffix));
        User admin = new User();
        admin.setEmail(email);
        admin.setRole(OrgRoles.SUPER_ADMIN);
        admin.setUsername("superadmin_" + suffix);
        admin.setNickname("SuperAdmin_" + suffix);
        admin.setPasswordHash(passwords.encode(password));
        setNewVersion(admin);
        users.save(admin);
    }

    private static void setNewVersion(User admin) {
        admin.setBootstrapCredentialVersion(UUID.randomUUID());
        admin.setUpdatedAt(Instant.now());
    }

    private void applyProduction(Environment env) {
        String email = env.getProperty("BOOTSTRAP_SUPER_ADMIN_EMAIL", "").strip().toLowerCase(Locale.ROOT);
        String password = env.getProperty("BOOTSTRAP_SUPER_ADMIN_PASSWORD", "");
        String rotationId = env.getProperty("BOOTSTRAP_SUPER_ADMIN_ROTATION_ID", "").strip();

        jdbc.execute("SELECT pg_advisory_xact_lock(18679, 80)");
        User managed = users.findByBootstrapCredentialVersionIsNotNull().orElse(null);

        if (email.isEmpty() && password.isEmpty()) {
            reportReadiness(managed);
            return;
        }
        String problem = productionProblem(email, password);
        if (problem != null) {
            log.error("[super-admin bootstrap] Production credentials rejected: {}. Nothing was changed.", problem);
            reportReadiness(managed);
            return;
        }

        if (managed == null) {
            if (users.findByEmail(email).isPresent()) {
                log.error("[super-admin bootstrap] The configured email already belongs to an existing account. "
                        + "It is never promoted automatically. Configure a new email.");
                reportReadiness(null);
                return;
            }
            create(email, password);
            saveRotation(rotationId);
            log.info("[super-admin bootstrap] Production administrator created.");
            return;
        }

        if (!"ACTIVE".equals(managed.getAccountStatus()) || !OrgRoles.hq(managed.getRole())) {
            log.error("[super-admin bootstrap] The managed production administrator is inactive or no longer an administrator. "
                    + "Nothing was changed.");
            return;
        }
        if (rotationId.isEmpty() || sha256(rotationId).equals(storedRotation())) {
            log.info("[super-admin bootstrap] Production administrator already configured. No changes.");
            return;
        }
        if (!email.equals(managed.getEmail()) && users.findByEmail(email).isPresent()) {
            log.error("[super-admin bootstrap] Rotation rejected: the configured email belongs to another account.");
            return;
        }
        managed.setEmail(email);
        managed.setPasswordHash(passwords.encode(password));
        managed.setRecoveryCodeHash(null);
        managed.setRecoveryCodeLookup(null);
        managed.setRecoveryCodeIssuedAt(null);
        managed.setRecoveryFailedAttempts(0);
        managed.setRecoveryLockedUntil(null);
        setNewVersion(managed);
        users.save(managed);
        saveRotation(rotationId);
        log.info("[super-admin bootstrap] Production administrator credentials rotated. Previous sessions are invalid.");
    }

    private void reportReadiness(User managed) {
        boolean ready = managed != null && "ACTIVE".equals(managed.getAccountStatus()) && OrgRoles.hq(managed.getRole());
        if (!ready) {
            Integer active = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM users
                     WHERE role IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN') AND account_status = 'ACTIVE'
                    """, Integer.class);
            ready = active != null && active > 0;
        }
        if (!ready) {
            log.error("[super-admin bootstrap] Production has no active super administrator. Set "
                    + "BOOTSTRAP_SUPER_ADMIN_EMAIL and BOOTSTRAP_SUPER_ADMIN_PASSWORD as Railway secret variables before opening the service.");
        }
    }

    private String productionProblem(String email, String password) {
        if (!validEmail(email)) return "invalid email";
        if (SEED_EMAIL.equals(email)) return "the public seed email is not allowed";
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (password.isBlank() || password.codePointCount(0, password.length()) < PRODUCTION_MIN_PASSWORD_LENGTH || bytes > 72) {
            return "password must have at least " + PRODUCTION_MIN_PASSWORD_LENGTH + " characters and at most 72 UTF-8 bytes";
        }
        for (String publicHash : publicSeedHashes()) {
            if (passwords.matches(password, publicHash)) return "the publicly documented seed password is not allowed";
        }
        return null;
    }

    /** Hashes published in the seed migration; a password matching one of them is public knowledge. */
    static List<String> publicSeedHashes() {
        try (InputStream in = SuperAdminBootstrapRunner.class.getClassLoader().getResourceAsStream(SEED_MIGRATION)) {
            if (in == null) return List.of();
            Matcher m = BCRYPT.matcher(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            List<String> hashes = new java.util.ArrayList<>();
            while (m.find()) hashes.add(m.group());
            return hashes;
        } catch (IOException ex) {
            return List.of();
        }
    }

    private String storedRotation() {
        List<String> rows = jdbc.queryForList(
                "SELECT rotation_id_sha256 FROM super_admin_bootstrap_state WHERE id = 1", String.class);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void saveRotation(String rotationId) {
        jdbc.update("""
                INSERT INTO super_admin_bootstrap_state (id, rotation_id_sha256, applied_at) VALUES (1, ?, NOW())
                ON CONFLICT (id) DO UPDATE SET rotation_id_sha256 = EXCLUDED.rotation_id_sha256, applied_at = NOW()
                """, rotationId.isEmpty() ? null : sha256(rotationId));
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean validEmail(String value) {
        return value.length() <= 254 && EMAIL.matcher(value).matches();
    }

    private static boolean validPassword(String value) {
        int bytes = value.getBytes(StandardCharsets.UTF_8).length;
        return value.codePointCount(0, value.length()) >= 6 && bytes <= 72 && !value.isBlank();
    }
}
