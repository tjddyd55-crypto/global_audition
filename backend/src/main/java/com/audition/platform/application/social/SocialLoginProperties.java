package com.audition.platform.application.social;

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
    private final long signupTicketTtlSeconds;

    public SocialLoginProperties(
            @Value("${app.social-login.google-client-ids:}") String googleClientIds,
            @Value("${app.social-login.apple-client-ids:}") String appleClientIds,
            @Value("${app.social-login.signup-ticket-ttl-seconds:900}") long signupTicketTtlSeconds) {
        this.googleClientIds = split(googleClientIds);
        this.appleClientIds = split(appleClientIds);
        this.signupTicketTtlSeconds = signupTicketTtlSeconds <= 0 ? 900 : signupTicketTtlSeconds;
    }

    public boolean googleEnabled() {
        return !googleClientIds.isEmpty();
    }

    public boolean appleEnabled() {
        return !appleClientIds.isEmpty();
    }

    public Set<String> audiences(SocialProvider provider) {
        return provider == SocialProvider.GOOGLE ? googleClientIds : appleClientIds;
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
