package com.audition.platform.application.iap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

/**
 * Fail-closed when LIVE/production RTDN would accept unsigned pushes.
 */
@Component
public class IapGoogleRtdnStartupGuard implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(IapGoogleRtdnStartupGuard.class);

    private final IapGuardProperties iapProperties;
    private final String pubsubAudience;

    public IapGoogleRtdnStartupGuard(
            IapGuardProperties iapProperties,
            @Value("${GOOGLE_PUBSUB_AUDIENCE:}") String pubsubAudience) {
        this.iapProperties = iapProperties;
        this.pubsubAudience = pubsubAudience == null ? "" : pubsubAudience.trim();
    }

    @Override
    public void onApplicationEvent(@NonNull ApplicationReadyEvent event) {
        validatePubsubAudienceOrThrow();
    }

    void validatePubsubAudienceOrThrow() {
        if (!iapProperties.isLiveEnabled()) {
            return;
        }
        if (pubsubAudience.isBlank()) {
            log.error("[iap] GOOGLE_PUBSUB_AUDIENCE is required when app.iap.live.enabled");
            throw new IllegalStateException("GOOGLE_PUBSUB_AUDIENCE_REQUIRED_FOR_LIVE_IAP");
        }
    }
}