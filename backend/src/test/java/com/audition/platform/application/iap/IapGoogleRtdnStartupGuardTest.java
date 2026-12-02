package com.audition.platform.application.iap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IapGoogleRtdnStartupGuardTest {

    @Test
    void liveWithoutAudienceFailsStartup() {
        IapGuardProperties props = new IapGuardProperties();
        props.setLiveEnabled(true);
        IapGoogleRtdnStartupGuard guard = new IapGoogleRtdnStartupGuard(props, "");
        assertThrows(IllegalStateException.class, guard::validatePubsubAudienceOrThrow);
    }

    @Test
    void liveWithAudiencePasses() {
        IapGuardProperties props = new IapGuardProperties();
        props.setLiveEnabled(true);
        IapGoogleRtdnStartupGuard guard =
                new IapGoogleRtdnStartupGuard(props, "https://rtdn.example/audience");
        assertDoesNotThrow(guard::validatePubsubAudienceOrThrow);
    }
}