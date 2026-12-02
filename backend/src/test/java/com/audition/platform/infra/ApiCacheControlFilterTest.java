package com.audition.platform.infra;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiCacheControlFilterTest {

    private final ApiCacheControlFilter filter = new ApiCacheControlFilter();

    @Test
    void skipsPublicR2ProxyPaths() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/r2/profile/x.jpg");
        assertTrue(filter.shouldNotFilter(request));
    }

    @Test
    void filtersOtherApiPaths() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/me");
        assertFalse(filter.shouldNotFilter(request));
    }
}