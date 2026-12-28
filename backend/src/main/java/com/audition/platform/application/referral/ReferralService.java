package com.audition.platform.application.referral;

import com.audition.platform.application.credit.CreditGrantReason;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.application.points.PointWallet;
import com.audition.platform.application.points.PointsService;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class ReferralService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final PointsService points;
    private final PointWallet wallets;
    private final CreditService credits;

    public ReferralService(
            JdbcTemplate jdbc,
            UserRepository users,
            PointsService points,
            PointWallet wallets,
            CreditService credits) {
        this.jdbc = jdbc;
        this.users = users;
        this.points = points;
        this.wallets = wallets;
        this.credits = credits;
    }

    public record Policy(boolean enabled, String ledger, long rewardAmount, int perUserCap, String milestone) {}

    public record Dashboard(String code, String ledger, boolean rewardsEnabled, int invitedCount, int rewardedCount,
                            List<Map<String, Object>> history) {}

    @Transactional
    public String myCode(UUID userId) {
        jdbc.update("INSERT INTO referral_codes(user_id, code) VALUES (?, ?) ON CONFLICT DO NOTHING",
                userId, newCode());
        points.inviteCode(userId);
        return jdbc.queryForObject("SELECT code FROM referral_codes WHERE user_id=?", String.class, userId);
    }

    @Transactional
    public void capture(UUID invitedUserId, String rawCode) {
        if (rawCode == null || rawCode.isBlank()) return;
        UUID inviter = resolveInviter(rawCode.trim());
        if (inviter == null || inviter.equals(invitedUserId)) return;
        User inviterUser = users.findById(inviter).orElse(null);
        if (inviterUser == null || !"ACTIVE".equals(inviterUser.getAccountStatus())) return;
        jdbc.update("""
                INSERT INTO referral_attributions(invited_user_id, inviter_user_id, code)
                VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                """, invitedUserId, inviter, rawCode.trim());
        points.registerReferral(invitedUserId, legacyUuid(inviter));
    }

    @Transactional
    public void completeQualifiedSignup(UUID invitedUserId) {
        markQualified(invitedUserId);
        tryReward(invitedUserId, "QUALIFIED_SIGNUP");
    }

    @Transactional
    public void completeFirstApplication(UUID invitedUserId) {
        markQualified(invitedUserId);
        tryReward(invitedUserId, "FIRST_APPLICATION");
    }

    public Dashboard dashboard(UUID userId) {
        String code = myCode(userId);
        Policy policy = policy();
        Integer invited = jdbc.queryForObject(
                "SELECT COUNT(*) FROM referral_attributions WHERE inviter_user_id=?", Integer.class, userId);
        Integer rewarded = jdbc.queryForObject(
                "SELECT COUNT(*) FROM referral_reward_audit WHERE inviter_user_id=?", Integer.class, userId);
        List<Map<String, Object>> history = jdbc.queryForList("""
                SELECT invited_user_id, ledger, amount, milestone, created_at
                FROM referral_reward_audit WHERE inviter_user_id=? ORDER BY created_at DESC LIMIT 50
                """, userId);
        return new Dashboard(code, policy.ledger(), policy.enabled(),
                invited == null ? 0 : invited, rewarded == null ? 0 : rewarded, history);
    }

    public Policy policy() {
        return jdbc.query("""
                SELECT enabled, ledger, reward_amount, per_user_cap, milestone FROM referral_reward_policy WHERE singleton
                """, (rs, n) -> new Policy(rs.getBoolean(1), rs.getString(2), rs.getLong(3), rs.getInt(4), rs.getString(5)))
                .stream().findFirst()
                .orElse(new Policy(false, "POINTS", 100, 10, "QUALIFIED_SIGNUP"));
    }

    @Transactional
    public Policy updatePolicy(boolean enabled, String ledger, long rewardAmount, int perUserCap, String milestone) {
        SuperAdminAuthHelper.requireSuperAdmin();
        String nextLedger = "CREDITS".equalsIgnoreCase(ledger) ? "CREDITS" : "POINTS";
        String nextMilestone = "FIRST_APPLICATION".equalsIgnoreCase(milestone) ? "FIRST_APPLICATION" : "QUALIFIED_SIGNUP";
        long maxAmount = "CREDITS".equals(nextLedger) ? 10_000L : 1_000_000L;
        if (rewardAmount < 1 || rewardAmount > maxAmount || perUserCap < 1 || perUserCap > 1000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "INVALID_REFERRAL_POLICY");
        }
        jdbc.update("""
                UPDATE referral_reward_policy
                SET enabled=?, ledger=?, reward_amount=?, per_user_cap=?, milestone=?, updated_at=NOW(), updated_by=?
                WHERE singleton
                """, enabled, nextLedger, rewardAmount, perUserCap, nextMilestone, SecurityUtils.getCurrentUserId());
        return policy();
    }

    private void tryReward(UUID invitedUserId, String milestone) {
        Policy policy = policy();
        if (!policy.enabled() || !policy.milestone().equals(milestone)) return;
        Attribution row = lockAttribution(invitedUserId);
        if (row == null || row.rewardedAt() != null) return;
        lockInviter(row.inviter());
        if (legacyReferralCompleted(invitedUserId) || alreadyRewarded(invitedUserId)) return;
        if (overCap(row.inviter(), policy.perUserCap())) return;
        String reference = grant(row.inviter(), invitedUserId, policy);
        jdbc.update("""
                INSERT INTO referral_reward_audit(id, inviter_user_id, invited_user_id, ledger, amount, milestone, ledger_reference)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), row.inviter(), invitedUserId, policy.ledger(), policy.rewardAmount(),
                milestone, reference);
        jdbc.update("UPDATE referral_attributions SET rewarded_at=NOW() WHERE invited_user_id=? AND rewarded_at IS NULL",
                invitedUserId);
        jdbc.update("UPDATE point_referrals SET completed_at=NOW() WHERE invited_user_id=? AND completed_at IS NULL",
                invitedUserId);
    }

    private String grant(UUID inviter, UUID invited, Policy policy) {
        if ("CREDITS".equals(policy.ledger())) {
            credits.grantCredits(inviter, policy.rewardAmount(), CreditGrantReason.REFERRAL_REWARD,
                    invited.toString(), null, "referral reward");
            return "credit:" + invited;
        }
        var wallet = wallets.lock(inviter);
        wallets.post(inviter, wallet, policy.rewardAmount(), "EARN", "REFERRAL_REWARD", "REFERRAL",
                null, null, null, invited, "referral:" + invited, PointWallet.today());
        return "point:" + invited;
    }

    private void markQualified(UUID invitedUserId) {
        jdbc.update("""
                UPDATE referral_attributions SET qualified_at=NOW()
                WHERE invited_user_id=? AND qualified_at IS NULL
                """, invitedUserId);
    }

    private Attribution lockAttribution(UUID invitedUserId) {
        return jdbc.query("""
                SELECT inviter_user_id, rewarded_at FROM referral_attributions WHERE invited_user_id=? FOR UPDATE
                """, (rs, n) -> new Attribution(rs.getObject(1, UUID.class), rs.getTimestamp(2) == null
                ? null : rs.getTimestamp(2).toInstant()), invitedUserId).stream().findFirst().orElse(null);
    }

    /** 추천인 단위로 잠가 동시 자격 충족이 1인 상한을 넘기지 않게 한다. */
    private void lockInviter(UUID inviter) {
        jdbc.query("SELECT id FROM users WHERE id=? FOR UPDATE", (rs, n) -> rs.getObject(1, UUID.class), inviter);
    }

    /**
     * 레거시 포인트 추천이 이미 지급됐으면 신규 원장(포인트·크레딧)도 지급하지 않는다.
     * 행을 잠가 confirmReferral 과 같은 초대의 이중 지급을 막는다.
     */
    private boolean legacyReferralCompleted(UUID invitedUserId) {
        return jdbc.query("""
                SELECT completed_at FROM point_referrals WHERE invited_user_id=? FOR UPDATE
                """, (rs, n) -> rs.getTimestamp(1) != null, invitedUserId)
                .stream().findFirst().orElse(false);
    }

    private boolean alreadyRewarded(UUID invitedUserId) {
        Boolean exists = jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM referral_reward_audit WHERE invited_user_id=?)",
                Boolean.class, invitedUserId);
        return Boolean.TRUE.equals(exists);
    }

    private boolean overCap(UUID inviter, int cap) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM referral_reward_audit WHERE inviter_user_id=?", Integer.class, inviter);
        return count != null && count >= cap;
    }

    private UUID resolveInviter(String raw) {
        String code = raw.trim();
        UUID fromNew = jdbc.query("SELECT user_id FROM referral_codes WHERE lower(code)=lower(?)",
                (rs, n) -> rs.getObject(1, UUID.class), code).stream().findFirst().orElse(null);
        if (fromNew != null) return fromNew;
        UUID uuid = parseUuid(code);
        if (uuid == null) return null;
        return jdbc.query("SELECT user_id FROM point_invite_codes WHERE code=?",
                (rs, n) -> rs.getObject(1, UUID.class), uuid).stream().findFirst().orElse(null);
    }

    private UUID legacyUuid(UUID inviter) {
        return points.inviteCode(inviter);
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String newCode() {
        StringBuilder sb = new StringBuilder("GA");
        for (int i = 0; i < 8; i++) {
            sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }

    private record Attribution(UUID inviter, Instant rewardedAt) {}
}
