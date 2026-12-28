package com.audition.platform.application.social;

/** 공급자 JWKS 검증을 통과한 신원. 이메일은 토큰에 있을 때만 채운다. */
public record VerifiedSocialIdentity(
        SocialProvider provider,
        String subject,
        String email,
        boolean emailVerified,
        boolean privateRelay,
        String fullName) {
}
