-- V17 seeds a SUPER_ADMIN whose initial password is documented in the public repository.
-- Disable that account everywhere: suspend it, drop its admin role and make its password
-- unusable (not a BCrypt hash, so no password can match). Accounts managed by the
-- environment bootstrap (bootstrap_credential_version IS NOT NULL) are left untouched.
-- Re-running is a no-op once the account is disabled.
UPDATE users
   SET account_status = 'SUSPENDED',
       role = CASE WHEN role IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN') THEN 'APPLICANT' ELSE role END,
       password_hash = '!disabled-seed-account',
       recovery_code_hash = NULL,
       recovery_code_lookup = NULL,
       recovery_code_issued_at = NULL,
       updated_at = NOW()
 WHERE lower(email) = 'superadmin@audition.local'
   AND bootstrap_credential_version IS NULL
   AND (account_status <> 'SUSPENDED'
        OR role IN ('SUPER_ADMIN', 'GLOBAL_SUPER_ADMIN')
        OR password_hash <> '!disabled-seed-account'
        OR recovery_code_hash IS NOT NULL);
