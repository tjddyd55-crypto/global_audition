package com.audition.platform.application.social;

import com.audition.platform.infra.JwtSecretPolicy;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.MacAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/** 소셜 신규 가입을 짧게 이어 주는 HMAC 티켓. 세션 JWT 와 용도를 섞지 않는다. */
@Component
public class SocialSignupTickets {
    private static final String PURPOSE = "social_signup";

    private final SecretKey key;
    private final MacAlgorithm algorithm;
    private final SocialLoginProperties properties;

    public SocialSignupTickets(
            @Value("${app.jwt.secret:}") String secret,
            SocialLoginProperties properties) {
        String accepted = JwtSecretPolicy.requireAcceptable(secret);
        this.algorithm = JwtSecretPolicy.hmacAlgorithm(accepted);
        this.key = Keys.hmacShaKeyFor(accepted.getBytes(StandardCharsets.UTF_8));
        this.properties = properties;
    }

    public String issue(VerifiedSocialIdentity identity) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(identity.subject())
                .claim("purpose", PURPOSE)
                .claim("provider", identity.provider().name())
                .claim("email", identity.email())
                .claim("emailVerified", identity.emailVerified())
                .claim("privateRelay", identity.privateRelay())
                .claim("fullName", identity.fullName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(properties.signupTicketTtlSeconds())))
                .signWith(key, algorithm)
                .compact();
    }

    public VerifiedSocialIdentity parse(String ticket) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(ticket).getPayload();
            if (!PURPOSE.equals(claims.get("purpose", String.class))) {
                throw invalid();
            }
            SocialProvider provider = SocialLoginProperties.parseProvider(claims.get("provider", String.class));
            if (provider == null || claims.getSubject() == null) {
                throw invalid();
            }
            return new VerifiedSocialIdentity(
                    provider,
                    claims.getSubject(),
                    claims.get("email", String.class),
                    Boolean.TRUE.equals(claims.get("emailVerified", Boolean.class)),
                    Boolean.TRUE.equals(claims.get("privateRelay", Boolean.class)),
                    claims.get("fullName", String.class));
        } catch (JwtException | IllegalArgumentException ex) {
            throw invalid();
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "SOCIAL_SIGNUP_TICKET_INVALID");
    }
}
