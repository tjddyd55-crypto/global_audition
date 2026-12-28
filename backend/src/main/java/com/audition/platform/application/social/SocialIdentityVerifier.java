package com.audition.platform.application.social;

import org.springframework.stereotype.Component;

/** 공급자별 토큰 검증을 한곳으로 모은다. Facebook 은 Graph/OIDC, Google·Apple 은 JWKS ID 토큰이다. */
@Component
public class SocialIdentityVerifier {
    private final SocialIdTokenVerifier idTokens;
    private final FacebookTokenVerifier facebookTokens;

    public SocialIdentityVerifier(SocialIdTokenVerifier idTokens, FacebookTokenVerifier facebookTokens) {
        this.idTokens = idTokens;
        this.facebookTokens = facebookTokens;
    }

    public VerifiedSocialIdentity verify(SocialProvider provider, String token, String nonce, String fullName) {
        if (provider == SocialProvider.FACEBOOK) {
            return facebookTokens.verify(token, fullName);
        }
        return idTokens.verify(provider, token, nonce, fullName);
    }
}
