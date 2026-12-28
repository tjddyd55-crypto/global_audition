package com.audition.platform.application.account;

import com.audition.platform.api.dto.SocialLoginRequest;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.org.OrgRoles;
import com.audition.platform.application.social.SocialAccountStore;
import com.audition.platform.application.social.SocialAuthService;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import com.audition.platform.infra.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AccountDeletionService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CreditService creditService;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final SocialAccountStore socialAccounts;
    private final SocialAuthService socialAuth;

    public AccountDeletionService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            CreditService creditService,
            JdbcTemplate jdbc,
            ObjectMapper objectMapper,
            SocialAccountStore socialAccounts,
            SocialAuthService socialAuth) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.creditService = creditService;
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.socialAccounts = socialAccounts;
        this.socialAuth = socialAuth;
    }

    public record Eligibility(
            boolean allowed,
            List<String> blockers,
            long creditBalance,
            boolean creditForfeitRequired,
            String role,
            boolean passwordRequired) {
    }

    @Transactional(readOnly = true)
    public Eligibility eligibility(UUID userId) {
        User user = loadActive(userId);
        List<String> blockers = blockersFor(user);
        long balance = creditService.getBalance(userId);
        return new Eligibility(
                blockers.isEmpty(),
                blockers,
                balance,
                balance > 0,
                user.getRole(),
                user.isPasswordLoginEnabled());
    }

    @Transactional
    public void deleteSelf(String currentPassword, boolean agreeCreditForfeit, String confirmPhrase) {
        deleteSelf(currentPassword, agreeCreditForfeit, confirmPhrase, null, null, null);
    }

    @Transactional
    public void deleteSelf(
            String currentPassword,
            boolean agreeCreditForfeit,
            String confirmPhrase,
            String socialProvider,
            String socialIdToken,
            String socialNonce) {
        UUID userId = requireUser();
        User user = loadActive(userId);
        List<String> blockers = blockersFor(user);
        if (!blockers.isEmpty()) {
            audit(userId, userId, "BLOCKED", Map.of("blockers", blockers));
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.join("; ", blockers));
        }
        confirmIdentity(user, currentPassword, socialProvider, socialIdToken, socialNonce);
        if (!"DELETE".equals(normalizeConfirm(confirmPhrase))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "확인 문구가 올바르지 않습니다.");
        }
        long balance = creditService.getBalance(userId);
        if (balance > 0 && !agreeCreditForfeit) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잔여 크레딧 소멸에 동의해야 합니다.");
        }

        UUID auditId = audit(userId, userId, "STARTED", Map.of("creditBalance", balance));
        if (balance > 0) {
            forfeitCredits(userId, balance);
        }
        hideOwnPublicContent(userId);
        anonymizeOwnApplications(userId);
        revokePush(userId);
        socialAccounts.deleteForUser(userId);
        anonymizeUserRow(user);
        auditComplete(auditId, Map.of("creditForfeited", balance));
    }

    private List<String> blockersFor(User user) {
        List<String> out = new ArrayList<>();
        String role = user.getRole() == null ? "" : user.getRole().trim();
        if (OrgRoles.hq(role) || OrgRoles.countryAdmin(role) || OrgRoles.countryStaff(role)) {
            out.add("관리자·운영 계정은 스스로 탈퇴할 수 없습니다. 본사에 문의하세요.");
        }
        if (OrgRoles.agencyOperator(role)) {
            out.add("기획사 계정은 계약·정산 확인 후 고객지원을 통해 탈퇴를 요청해야 합니다.");
        }
        int pendingPayments = count("""
                SELECT COUNT(*) FROM payment_orders
                WHERE user_id = ? AND status IN ('CREATED', 'READY')
                """, user.getId());
        if (pendingPayments > 0) {
            out.add("진행 중인 결제가 있습니다. 완료 또는 취소 후 다시 시도하세요.");
        }
        int openLinks = count("""
                SELECT COUNT(*) FROM customer_payment_links
                WHERE target_user_id = ? AND link_status IN ('ISSUED', 'IN_PROGRESS')
                """, user.getId());
        if (openLinks > 0) {
            out.add("진행 중인 고객 결제 링크가 있습니다. 고객지원에 문의하세요.");
        }
        int openCasting = count("""
                SELECT COUNT(*) FROM casting_offers
                WHERE talent_user_id = ? AND status IN ('SENT', 'READ')
                """, user.getId());
        if (openCasting > 0) {
            out.add("응답 대기 중인 캐스팅 제안이 있습니다. 처리 후 탈퇴하세요.");
        }
        return out;
    }

    private void forfeitCredits(UUID userId, long balance) {
        jdbc.update("""
                INSERT INTO credit_transactions
                (id, user_id, amount, type, reason, reference_id, created_at, before_balance, after_balance)
                SELECT gen_random_uuid(), ?, ?, 'DEBIT', 'ACCOUNT_DELETION_FORFEIT', 'account-deletion', NOW(),
                       balance, 0 FROM user_credits WHERE user_id = ?
                """, userId, -balance, userId);
        jdbc.update("UPDATE user_credits SET balance = 0, test_balance = 0, updated_at = NOW() WHERE user_id = ?", userId);
        jdbc.update("UPDATE credit_lots SET remaining_credits = 0 WHERE user_id = ? AND remaining_credits > 0", userId);
    }

    private void hideOwnPublicContent(UUID userId) {
        jdbc.update("""
                UPDATE users SET is_channel_public = FALSE, channel_moderation_hidden = TRUE, updated_at = NOW()
                WHERE id = ?
                """, userId);
        jdbc.update("""
                UPDATE channel_videos SET visibility = 'PRIVATE', moderation_hidden = TRUE, updated_at = NOW()
                WHERE owner_id = ?
                """, userId);
    }

    private void anonymizeOwnApplications(UUID userId) {
        jdbc.update("""
                UPDATE applications SET
                  applicant_name = NULL,
                  intro_text = NULL,
                  message = NULL
                WHERE applicant_id = ?
                """, userId);
    }

    private void confirmIdentity(
            User user, String currentPassword, String socialProvider, String socialIdToken, String socialNonce) {
        if (user.isPasswordLoginEnabled()) {
            if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "비밀번호가 일치하지 않습니다.");
            }
            return;
        }
        SocialLoginRequest reauth = new SocialLoginRequest();
        reauth.setProvider(socialProvider);
        reauth.setIdToken(socialIdToken);
        reauth.setNonce(socialNonce);
        socialAuth.requireLinkedIdentity(user.getId(), reauth);
    }

    private void revokePush(UUID userId) {
        jdbc.update("UPDATE android_push_installations SET active = FALSE WHERE user_id = ?", userId);
        jdbc.update("UPDATE ios_push_installations SET active = FALSE WHERE user_id = ?", userId);
    }

    private void anonymizeUserRow(User user) {
        String token = user.getId().toString().substring(0, 8);
        user.setEmail("deleted-" + token + "@deleted.invalid");
        user.setNickname("deleted_" + token);
        user.setUsername("deleted_" + token);
        user.setDisplayName(null);
        user.setName(null);
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setProfileImageUrl(null);
        user.setShortBio(null);
        user.setBio(null);
        user.setIntroText(null);
        user.setCareerText(null);
        user.setRecoveryCodeHash(null);
        user.setRecoveryCodeLookup(null);
        user.setRecoveryCodeIssuedAt(null);
        user.setAccountStatus("DELETED");
        user.setBootstrapCredentialVersion(null);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
        jdbc.update("DELETE FROM user_sns_links WHERE user_id = ?", user.getId());
    }

    private int count(String sql, UUID userId) {
        Integer n = jdbc.queryForObject(sql, Integer.class, userId);
        return n == null ? 0 : n;
    }

    private User loadActive(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용자를 찾을 수 없습니다."));
        if (!"ACTIVE".equals(user.getAccountStatus())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "계정이 활성 상태가 아닙니다.");
        }
        return user;
    }

    private UUID audit(UUID userId, UUID actor, String outcome, Map<String, Object> detail) {
        UUID id = UUID.randomUUID();
        String json = toJson(detail);
        jdbc.update("""
                INSERT INTO account_deletion_audit (id, user_id, actor_user_id, outcome, detail_json, requested_at)
                VALUES (?, ?, ?, ?, ?::jsonb, NOW())
                """, id, userId, actor, outcome, json);
        return id;
    }

    private void auditComplete(UUID auditId, Map<String, Object> detail) {
        String json = toJson(detail);
        jdbc.update("""
                UPDATE account_deletion_audit
                SET outcome = 'COMPLETED', detail_json = COALESCE(detail_json, '{}'::jsonb) || ?::jsonb,
                    completed_at = NOW()
                WHERE id = ?
                """, json, auditId);
    }

    private String toJson(Map<String, Object> detail) {
        try {
            return objectMapper.writeValueAsString(detail == null ? Map.of() : detail);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static String normalizeConfirm(String phrase) {
        return phrase == null ? "" : phrase.trim().toUpperCase(Locale.ROOT);
    }

    private static UUID requireUser() {
        UUID id = SecurityUtils.getCurrentUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return id;
    }
}