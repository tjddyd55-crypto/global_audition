package com.audition.platform.application.notifications;

import com.audition.platform.application.i18n.ContentLocales;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class IosPushInstallations {
    /** APNs 기기 토큰은 16진 문자열이다. Expo 토큰과 형식이 다르다. */
    private static final Pattern APNS_TOKEN = Pattern.compile("[0-9a-fA-F]{64,200}");
    private final JdbcTemplate jdbc;

    public IosPushInstallations(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void attach(UUID userId, UUID id, String token, String rawLocale) {
        String normalized = normalizeToken(token);
        String locale = ContentLocales.normalize(rawLocale);
        try {
            jdbc.update("""
                    INSERT INTO ios_push_installations (id, user_id, apns_token, locale)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT (id) DO UPDATE SET
                        registered_at = CASE
                            WHEN ios_push_installations.user_id = EXCLUDED.user_id AND ios_push_installations.active
                            THEN ios_push_installations.registered_at ELSE NOW() END,
                        user_id = EXCLUDED.user_id, apns_token = EXCLUDED.apns_token,
                        locale = EXCLUDED.locale, refreshed_at = NOW(), active = TRUE
                    """, id, userId, normalized, locale);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "IOS_PUSH_TOKEN_IN_USE");
        }
    }

    public void detach(UUID userId, UUID id) {
        jdbc.update("UPDATE ios_push_installations SET active=FALSE WHERE id=? AND user_id=?", id, userId);
    }

    static String normalizeToken(String token) {
        if (token == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_IOS_PUSH_TOKEN");
        }
        String compact = token.replace(" ", "").replace("<", "").replace(">", "");
        if (!APNS_TOKEN.matcher(compact).matches()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_IOS_PUSH_TOKEN");
        }
        return compact.toLowerCase(Locale.ROOT);
    }
}
