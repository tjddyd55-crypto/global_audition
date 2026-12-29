package com.audition.platform.application.social;

/** Facebook {@code debug_token} 응답에서 로그인 검증에 필요한 필드만 담는다. */
public record FacebookDebugToken(
        boolean valid,
        String appId,
        String userId,
        Long expiresAt,
        Long dataAccessExpiresAt) {
}
