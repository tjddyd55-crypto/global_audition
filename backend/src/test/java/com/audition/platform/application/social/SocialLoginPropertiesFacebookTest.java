package com.audition.platform.application.social;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocialLoginPropertiesFacebookTest {

    @Test
    void facebookStaysDisabledUnlessBothCredentialsArePresent() {
        assertFalse(new SocialLoginProperties("g", "a", "", "", 900).facebookEnabled());
        assertFalse(new SocialLoginProperties("g", "a", "fb-app", "", 900).facebookEnabled());
        assertFalse(new SocialLoginProperties("g", "a", "", "fb-secret", 900).facebookEnabled());
        assertTrue(new SocialLoginProperties("g", "a", "fb-app", "fb-secret", 900).facebookEnabled());
    }
}
