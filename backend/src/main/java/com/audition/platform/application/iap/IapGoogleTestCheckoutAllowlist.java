package com.audition.platform.application.iap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Production Google test checkout is limited to explicit app user IDs.
 * An empty list keeps checkout closed even when the test-checkout flag is on.
 */
@Component
public class IapGoogleTestCheckoutAllowlist {

    private final Set<UUID> userIds;

    public IapGoogleTestCheckoutAllowlist(
            @Value("${app.iap.google.test-checkout.user-ids:}") String rawUserIds) {
        this.userIds = parse(rawUserIds);
    }

    public boolean allows(UUID userId) {
        return userId != null && userIds.contains(userId);
    }

    static Set<UUID> parse(String rawUserIds) {
        Set<UUID> parsed = new LinkedHashSet<>();
        if (rawUserIds == null || rawUserIds.isBlank()) {
            return parsed;
        }
        for (String part : rawUserIds.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            parsed.add(UUID.fromString(trimmed));
        }
        return parsed;
    }
}
