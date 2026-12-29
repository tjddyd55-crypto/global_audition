package com.audition.platform.application.social;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class SocialAccountStore {
    private final JdbcTemplate jdbc;

    public SocialAccountStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UUID> findUserId(SocialProvider provider, String subject) {
        List<UUID> rows = jdbc.query("""
                SELECT user_id FROM user_social_accounts
                 WHERE provider = ? AND provider_subject = ?
                """, (rs, i) -> rs.getObject("user_id", UUID.class), provider.name(), subject);
        return rows.stream().findFirst();
    }

    public void link(UUID userId, VerifiedSocialIdentity identity) {
        try {
            jdbc.update("""
                    INSERT INTO user_social_accounts
                        (id, user_id, provider, provider_subject, email, email_verified, private_relay)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (provider, provider_subject) DO UPDATE SET
                        email = COALESCE(EXCLUDED.email, user_social_accounts.email),
                        email_verified = user_social_accounts.email_verified OR EXCLUDED.email_verified,
                        private_relay = user_social_accounts.private_relay OR EXCLUDED.private_relay,
                        updated_at = NOW()
                    WHERE user_social_accounts.user_id = EXCLUDED.user_id
                    """, UUID.randomUUID(), userId, identity.provider().name(), identity.subject(),
                    identity.email(), identity.emailVerified(), identity.privateRelay());
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SOCIAL_ACCOUNT_IN_USE");
        }
        UUID owner = findUserId(identity.provider(), identity.subject()).orElse(null);
        if (owner == null || !owner.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SOCIAL_ACCOUNT_IN_USE");
        }
    }

    public void deleteForUser(UUID userId) {
        jdbc.update("DELETE FROM user_social_accounts WHERE user_id = ?", userId);
    }

    /** 공급자 쪽 연결만 끊는다. 계정 행은 그대로 둔다. */
    public void unlink(SocialProvider provider, String subject) {
        jdbc.update("""
                DELETE FROM user_social_accounts
                 WHERE provider = ? AND provider_subject = ?
                """, provider.name(), subject);
    }

    public boolean linked(UUID userId, SocialProvider provider, String subject) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM user_social_accounts
                 WHERE user_id = ? AND provider = ? AND provider_subject = ?
                """, Integer.class, userId, provider.name(), subject);
        return count != null && count > 0;
    }
}
