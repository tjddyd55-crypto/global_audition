package com.audition.platform.application.media;

import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

/**
 * Bilibili 등 영상 공급자 on/off. Production 기본 OFF, 개발 환경 기본 ON (fail-closed).
 */
@Component
public class VideoProviderPolicy {

    private static final Set<String> PRODUCTION_NAMES = Set.of("production", "prod");

    private final Environment environment;

    public VideoProviderPolicy(Environment environment) {
        this.environment = environment;
    }

    public boolean bilibiliEnabled() {
        String raw = environment.getProperty("app.video.bilibili.enabled");
        if (raw != null && !raw.isBlank()) {
            return "true".equalsIgnoreCase(raw.trim());
        }
        return !production();
    }

    boolean production() {
        for (String key : new String[] {"RAILWAY_ENVIRONMENT_NAME", "RAILWAY_ENVIRONMENT", "app.runtime-environment"}) {
            if (PRODUCTION_NAMES.contains(normalized(environment.getProperty(key)))) {
                return true;
            }
        }
        for (String profile : environment.getActiveProfiles()) {
            if (PRODUCTION_NAMES.contains(normalized(profile))) {
                return true;
            }
        }
        return false;
    }

    private static String normalized(String value) {
        return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
    }
}