package com.audition.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppCorsConfigTest {

    @Test
    void parseCommaOriginsSplitsAndTrims() {
        var list = AppCorsConfig.parseCommaOrigins(" https://a.test ,https://b.test, ");
        assertTrue(list.contains("https://a.test"));
        assertTrue(list.contains("https://b.test"));
        assertEquals(2, list.size());
    }

    @Test
    void configuredExactOriginIsAllowedRailwayWildcardIsNot() {
        AppCorsConfig config = new AppCorsConfig();
        CorsConfigurationSource source = config.corsConfigurationSource("https://frontend-develop-3d3e.up.railway.app");

        MockHttpServletRequest allowed = request("https://frontend-develop-3d3e.up.railway.app");
        CorsConfiguration allowedCfg = source.getCorsConfiguration(allowed);
        assertNotNull(allowedCfg);
        assertEquals("https://frontend-develop-3d3e.up.railway.app",
                allowedCfg.checkOrigin("https://frontend-develop-3d3e.up.railway.app"));

        MockHttpServletRequest attacker = request("https://attacker-probe.up.railway.app");
        CorsConfiguration attackerCfg = source.getCorsConfiguration(attacker);
        assertNotNull(attackerCfg);
        org.junit.jupiter.api.Assertions.assertNull(
                attackerCfg.checkOrigin("https://attacker-probe.up.railway.app"));
    }

    @Test
    void localhostPatternStillAllowedWithoutExplicitConfig() {
        AppCorsConfig config = new AppCorsConfig();
        CorsConfigurationSource source = config.corsConfigurationSource("");
        CorsConfiguration cfg = source.getCorsConfiguration(request("http://localhost:3000"));
        assertNotNull(cfg);
        assertEquals("http://localhost:3000", cfg.checkOrigin("http://localhost:3000"));
    }

    private static MockHttpServletRequest request(String origin) {
        MockHttpServletRequest req = new MockHttpServletRequest("OPTIONS", "/api/public/config");
        req.addHeader(HttpHeaders.ORIGIN, origin);
        return req;
    }
}