package com.audition.platform.application.social;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URL;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Facebook 로그인 토큰을 서버에서만 검증한다.
 *
 * <p>기본 경로는 OAuth 액세스 토큰이다. {@code debug_token} 으로 앱 ID·유효·만료·user_id 를 확인한 뒤
 * {@code /me} 를 {@code appsecret_proof} 와 함께 호출한다. 클라이언트 ID/이메일은 신뢰하지 않는다.
 *
 * <p>Limited Login 이 발급하는 OIDC ID 토큰(JWT)은
 * {@code https://www.facebook.com/.well-known/oauth/openid/jwks/} 로 검증한다.
 */
@Component
public class FacebookTokenVerifier {
    static final String FACEBOOK_JWKS = "https://www.facebook.com/.well-known/oauth/openid/jwks/";
    static final String FACEBOOK_ISSUER = "https://www.facebook.com";
    private static final Pattern JWT_SHAPE = Pattern.compile("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$");
    private static final long CLOCK_SKEW_SECONDS = 60;

    private final SocialLoginProperties properties;
    private final FacebookGraphApi graph;
    private final ConfigurableJWTProcessor<SecurityContext> oidcProcessor;

    @Autowired
    public FacebookTokenVerifier(SocialLoginProperties properties, FacebookGraphApi graph) {
        this(properties, graph, remoteJwks(FACEBOOK_JWKS));
    }

    FacebookTokenVerifier(
            SocialLoginProperties properties,
            FacebookGraphApi graph,
            JWKSource<SecurityContext> facebookJwks) {
        this.properties = properties;
        this.graph = graph;
        this.oidcProcessor = processor(facebookJwks);
    }

    public VerifiedSocialIdentity verify(String token, String fullName) {
        if (token == null || token.isBlank()) {
            throw unauthorized();
        }
        if (!properties.facebookEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SOCIAL_LOGIN_NOT_CONFIGURED");
        }
        if (looksLikeJwt(token)) {
            return verifyOidc(token, fullName);
        }
        return verifyAccessToken(token, fullName);
    }

    static boolean looksLikeJwt(String token) {
        return token != null && JWT_SHAPE.matcher(token).matches();
    }

    private VerifiedSocialIdentity verifyAccessToken(String accessToken, String fullName) {
        FacebookDebugToken debug = graph.debugToken(accessToken);
        assertDebugToken(debug);
        FacebookProfile profile = graph.fetchMe(accessToken);
        if (profile.id() == null || !debug.userId().equals(profile.id())) {
            throw unauthorized();
        }
        return identity(profile.id(), profile.email(), firstNonBlank(fullName, profile.name()));
    }

    private void assertDebugToken(FacebookDebugToken debug) {
        if (debug == null || !debug.valid()) {
            throw unauthorized();
        }
        if (debug.appId() == null || !properties.facebookAppId().equals(debug.appId())) {
            throw unauthorized();
        }
        if (debug.userId() == null || debug.userId().isBlank()) {
            throw unauthorized();
        }
        Instant now = Instant.now();
        if (expired(debug.expiresAt(), now) || expired(debug.dataAccessExpiresAt(), now)) {
            throw unauthorized();
        }
    }

    private VerifiedSocialIdentity verifyOidc(String idToken, String fullName) {
        JWTClaimsSet claims = parseOidc(idToken);
        if (!FACEBOOK_ISSUER.equals(claims.getIssuer())) {
            throw unauthorized();
        }
        List<String> audience = claims.getAudience();
        if (audience == null || audience.stream().noneMatch(properties.facebookAppId()::equals)) {
            throw unauthorized();
        }
        Date exp = claims.getExpirationTime();
        if (exp == null || exp.toInstant().isBefore(Instant.now().minusSeconds(CLOCK_SKEW_SECONDS))) {
            throw unauthorized();
        }
        String subject = claims.getSubject();
        if (subject == null || subject.isBlank()) {
            throw unauthorized();
        }
        return identity(subject, stringClaim(claims, "email"), firstNonBlank(fullName, stringClaim(claims, "name")));
    }

    private JWTClaimsSet parseOidc(String idToken) {
        try {
            return oidcProcessor.process(idToken, null);
        } catch (Exception ex) {
            throw unauthorized();
        }
    }

    /**
     * Facebook 이메일은 확인된 주소만 내려 준다. 전화 가입 등으로 이메일이 없으면
     * 기존 소셜 규칙과 같이 이후 단계에서 {@code SOCIAL_EMAIL_REQUIRED} 로 막는다.
     */
    private static VerifiedSocialIdentity identity(String subject, String email, String name) {
        String normalized = email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
        boolean verified = normalized != null;
        return new VerifiedSocialIdentity(SocialProvider.FACEBOOK, subject, normalized, verified, false, name);
    }

    private static boolean expired(Long epochSeconds, Instant now) {
        if (epochSeconds == null || epochSeconds == 0L) {
            return false;
        }
        return Instant.ofEpochSecond(epochSeconds).isBefore(now.minusSeconds(CLOCK_SKEW_SECONDS));
    }

    private static String stringClaim(JWTClaimsSet claims, String name) {
        Object value = claims.getClaim(name);
        return value == null ? null : String.valueOf(value);
    }

    private static String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred.trim();
        }
        return fallback == null || fallback.isBlank() ? null : fallback.trim();
    }

    private static ConfigurableJWTProcessor<SecurityContext> processor(JWKSource<SecurityContext> jwkSource) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource));
        return processor;
    }

    private static JWKSource<SecurityContext> remoteJwks(String url) {
        try {
            return JWKSourceBuilder.create(new URL(url), new DefaultResourceRetriever(5000, 5000, 51200))
                    .retrying(true)
                    .outageTolerant(true)
                    .build();
        } catch (java.net.MalformedURLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "SOCIAL_TOKEN_INVALID");
    }
}
