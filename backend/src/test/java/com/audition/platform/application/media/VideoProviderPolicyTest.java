package com.audition.platform.application.media;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VideoProviderPolicyTest {

    @Test
    void productionDefaultsBilibiliOff() {
        var env = new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "production");
        assertFalse(new VideoProviderPolicy(env).bilibiliEnabled());
    }

    @Test
    void developmentDefaultsBilibiliOn() {
        var env = new MockEnvironment().withProperty("RAILWAY_ENVIRONMENT_NAME", "development");
        assertTrue(new VideoProviderPolicy(env).bilibiliEnabled());
    }

    @Test
    void explicitFlagOverridesDefault() {
        var prod = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT_NAME", "production")
                .withProperty("app.video.bilibili.enabled", "true");
        assertTrue(new VideoProviderPolicy(prod).bilibiliEnabled());
    }
}