package com.audition.platform.application.social;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Meta 데이터 삭제 콜백. Facebook 연결만 끊고 Global Audition 계정 자체는 유지한다.
 * 상태 조회는 확인 코드만 받고 이메일·Facebook user id 를 돌려주지 않는다.
 */
@Service
public class FacebookDataDeletionService {
    private static final int CONFIRMATION_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FacebookSignedRequest signedRequest;
    private final SocialAccountStore socialAccounts;
    private final JdbcTemplate jdbc;
    private final String publicBaseUrl;

    public FacebookDataDeletionService(
            FacebookSignedRequest signedRequest,
            SocialAccountStore socialAccounts,
            JdbcTemplate jdbc,
            @Value("${app.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.signedRequest = signedRequest;
        this.socialAccounts = socialAccounts;
        this.jdbc = jdbc;
        this.publicBaseUrl = trimSlash(publicBaseUrl);
    }

    @Transactional
    public Map<String, String> accept(String signedRequestRaw) {
        String facebookUserId = signedRequest.requireUserId(signedRequestRaw);
        socialAccounts.unlink(SocialProvider.FACEBOOK, facebookUserId);
        String confirmationCode = newConfirmationCode();
        jdbc.update("""
                INSERT INTO facebook_data_deletion_requests
                    (id, confirmation_code, facebook_user_id, status, created_at, completed_at)
                VALUES (?, ?, ?, 'COMPLETED', NOW(), NOW())
                """, UUID.randomUUID(), confirmationCode, facebookUserId);
        return Map.of(
                "url", publicBaseUrl + "/api/auth/social/facebook/data-deletion/" + confirmationCode,
                "confirmation_code", confirmationCode);
    }

    @Transactional(readOnly = true)
    public Map<String, String> status(String confirmationCode) {
        if (confirmationCode == null || confirmationCode.isBlank()) {
            throw notFound();
        }
        List<String> rows = jdbc.query("""
                SELECT status FROM facebook_data_deletion_requests WHERE confirmation_code = ?
                """, (rs, i) -> rs.getString("status"), confirmationCode.trim());
        if (rows.isEmpty()) {
            throw notFound();
        }
        return Map.of(
                "confirmationCode", confirmationCode.trim(),
                "status", rows.get(0),
                "message", "Facebook data deletion request has been processed.");
    }

    private static String newConfirmationCode() {
        byte[] bytes = new byte[CONFIRMATION_BYTES];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private static String trimSlash(String url) {
        if (url == null || url.isBlank()) {
            return "http://localhost:8080";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "FACEBOOK_DELETION_NOT_FOUND");
    }
}
