package com.audition.platform.application.social;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class SocialLoginProperties {
    private final Set<String> googleClientIds;
    private final Set<String> appleClientIds;
    private final String facebookAppId;
    private final String facebookAppSecret;
    private final long signupTicketTtlSeconds;

    @Autowired
    public SocialLoginProperties(
            @Value("${app.social-login.google-client-ids:}") String googleClientIds,
            @Value("${app.social-login.apple-client-ids:}") String appleClientIds,
            @Value("${app.social-login.facebook-app-id:}") String facebookAppId,
            @Value("${app.social-login.facebook-app-secret:}") String facebookAppSecret,
            @Value("${app.social-login.signup-ticket-ttl-seconds:900}") long signupTicketTtlSeconds) {
        this.googleClientIds = split(googleClientIds);
        this.appleClientIds = split(appleClientIds);
        this.facebookAppId = trimToEmpty(facebookAppId);
        this.facebookAppSecret = trimToEmpty(facebookAppSecret);
        this.signupTicketTtlSeconds = signupTicketTtlSeconds <= 0 ? 900 : signupTicketTtlSeconds;
    }

    /** 기존 Google/Apple 단위 테스트가 쓰던 생성자. Facebook 은 꺼진 상태로 둔다. */
    public SocialLoginProperties(String googleClientIds, String appleClientIds, long signupTicketTtlSeconds) {
        this(googleClientIds, appleClientIds, "", "", signupTicketTtlSeconds);
    }

    public boolean googleEnabled() {
        return !googleClientIds.isEmpty();
    }

    public boolean appleEnabled() {
        return !appleClientIds.isEmpty();
    }

    public boolean facebookEnabled() {
        return !facebookAppId.isEmpty() && !facebookAppSecret.isEmpty();
    }

    public Set<String> audiences(SocialProvider provider) {
        if (provider == SocialProvider.GOOGLE) {
            return googleClientIds;
        }
        if (provider == SocialProvider.APPLE) {
            return appleClientIds;
        }
        if (provider == SocialProvider.FACEBOOK && facebookEnabled()) {
            return Set.of(facebookAppId);
        }
        return Set.of();
    }

    public long signupTicketTtlSeconds() {
        return signupTicketTtlSeconds;
    }

    public List<String> googleClientIdList() {
        return List.copyOf(googleClientIds);
    }

    public List<String> appleClientIdList() {
        return List.copyOf(appleClientIds);
    }

    public String facebookAppId() {
        return facebookAppId;
    }

    public String facebookAppSecret() {
        return facebookAppSecret;
    }

    private static Set<String> split(String raw) {
        Set<String> out = new LinkedHashSet<>();
        if (raw == null || raw.isBlank()) {
            return out;
        }
        Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(out::add);
        return out;
    }

    private static String trimToEmpty(String raw) {
        return raw == null ? "" : raw.trim();
    }

    public static SocialProvider parseProvider(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return SocialProvider.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
