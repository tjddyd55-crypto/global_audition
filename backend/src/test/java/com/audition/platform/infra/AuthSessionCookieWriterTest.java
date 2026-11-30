package com.audition.platform.infra;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthSessionCookieWriterTest {

    @Test
    void secureRequestUsesConfigurableSameSite() {
        JwtService jwt = org.mockito.Mockito.mock(JwtService.class);
        org.mockito.Mockito.when(jwt.getExpirationMs()).thenReturn(86_400_000L);
        AuthSessionCookieWriter writer = new AuthSessionCookieWriter(jwt);
        org.springframework.test.util.ReflectionTestUtils.setField(writer, "enabled", true);
        org.springframework.test.util.ReflectionTestUtils.setField(writer, "sameSite", "Lax");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();
        writer.addAccessTokenCookie(request, response, "token-value");

        String setCookie = response.getHeader("Set-Cookie");
        assertTrue(setCookie != null && setCookie.contains("SameSite=Lax"));
    }
}