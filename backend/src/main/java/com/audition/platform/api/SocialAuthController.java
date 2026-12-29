package com.audition.platform.api;

import com.audition.platform.api.dto.AuthResponse;
import com.audition.platform.api.dto.SocialLoginRequest;
import com.audition.platform.api.dto.SocialLoginResponse;
import com.audition.platform.api.dto.SocialSignupRequest;
import com.audition.platform.application.social.SocialAuthService;
import com.audition.platform.infra.AuthSessionCookieWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/social")
public class SocialAuthController {
    private final SocialAuthService socialAuth;
    private final AuthSessionCookieWriter cookies;

    public SocialAuthController(SocialAuthService socialAuth, AuthSessionCookieWriter cookies) {
        this.socialAuth = socialAuth;
        this.cookies = cookies;
    }

    @PostMapping("/login")
    public SocialLoginResponse login(
            @Valid @RequestBody SocialLoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        SocialLoginResponse res = socialAuth.login(request);
        if (res.getSession() != null) {
            cookies.addAccessTokenCookie(httpRequest, httpResponse, res.getSession().getToken());
        }
        return res;
    }

    @PostMapping("/signup")
    public AuthResponse signup(
            @Valid @RequestBody SocialSignupRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthResponse res = socialAuth.completeSignup(request);
        cookies.addAccessTokenCookie(httpRequest, httpResponse, res.getToken());
        return res;
    }
}
