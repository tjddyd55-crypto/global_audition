package com.audition.platform.application.referral;

import com.audition.platform.application.points.PointWallet;
import com.audition.platform.application.points.PointsService;
import com.audition.platform.infra.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false"
})
class ReferralRewardIT {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        TestDatabase.register(registry);
        byte[] key = new byte[64];
        new SecureRandom().nextBytes(key);
        registry.add("app.jwt.secret", () -> Base64.getUrlEncoder().withoutPadding().encodeToString(key));
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired ReferralService referrals;
    @Autowired PointsService points;
    @Autowired PointWallet wallets;

    private UUID inviter;
    private boolean previousEnabled;
    private String previousLedger;
    private long previousAmount;
    private int previousCap;
    private String previousMilestone;

    @BeforeEach
    void setup() {
        var policy = referrals.policy();
        previousEnabled = policy.enabled();
        previousLedger = policy.ledger();
        previousAmount = policy.rewardAmount();
        previousCap = policy.perUserCap();
        previousMilestone = policy.milestone();
        inviter = user("inviter");
        referrals.myCode(inviter);
    }

    @AfterEach
    void cleanup() {
        jdbc.update("""
                UPDATE referral_reward_policy
                SET enabled=?, ledger=?, reward_amount=?, per_user_cap=?, milestone=?
                WHERE singleton
                """, previousEnabled, previousLedger, previousAmount, previousCap, previousMilestone);
        jdbc.update("DELETE FROM users WHERE email LIKE '%@referral.reward.it'");
    }

    @Test
    void skipsNewRewardWhenLegacyReferralAlreadyCompleted() {
        UUID invited = user("legacy");
        attribute(invited);
        jdbc.update("UPDATE point_referrals SET completed_at=NOW() WHERE invited_user_id=?", invited);
        enablePolicy(1);

        referrals.completeQualifiedSignup(invited);

        assertEquals(0, auditCount(invited));
        assertEquals(0, wallets.read(inviter).balance());
    }

    @Test
    void marksLegacyReferralCompletedSoConfirmDoesNotPayAgain() {
        UUID invited = user("once");
        attribute(invited);
        enablePolicy(5);

        referrals.completeQualifiedSignup(invited);
        long afterNew = wallets.read(inviter).balance();
        points.confirmReferral(invited);

        assertEquals(1, auditCount(invited));
        assertEquals(afterNew, wallets.read(inviter).balance());
        assertTrue(Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT completed_at IS NOT NULL FROM point_referrals WHERE invited_user_id=?",
                Boolean.class, invited)));
    }

    @Test
    void concurrentInviteesCannotExceedPerUserCap() throws Exception {
        UUID first = user("capA");
        UUID second = user("capB");
        attribute(first);
        attribute(second);
        enablePolicy(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        var a = pool.submit(() -> qualifyAfter(start, first));
        var b = pool.submit(() -> qualifyAfter(start, second));
        start.countDown();
        a.get(20, TimeUnit.SECONDS);
        b.get(20, TimeUnit.SECONDS);
        pool.shutdownNow();

        Integer rewards = jdbc.queryForObject(
                "SELECT COUNT(*) FROM referral_reward_audit WHERE inviter_user_id=?", Integer.class, inviter);
        assertEquals(1, rewards);
        assertEquals(50, wallets.read(inviter).balance());
    }

    private void qualifyAfter(CountDownLatch start, UUID invited) {
        try {
            start.await(10, TimeUnit.SECONDS);
            referrals.completeQualifiedSignup(invited);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }

    private void enablePolicy(int cap) {
        jdbc.update("""
                UPDATE referral_reward_policy
                SET enabled=TRUE, ledger='POINTS', reward_amount=50, per_user_cap=?, milestone='QUALIFIED_SIGNUP'
                WHERE singleton
                """, cap);
    }

    private void attribute(UUID invited) {
        jdbc.update("""
                INSERT INTO referral_attributions(invited_user_id, inviter_user_id, code)
                VALUES (?, ?, ?)
                """, invited, inviter, referrals.myCode(inviter));
        jdbc.update("""
                INSERT INTO point_referrals(invited_user_id, inviter_user_id)
                VALUES (?, ?)
                """, invited, inviter);
    }

    private int auditCount(UUID invited) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM referral_reward_audit WHERE invited_user_id=?", Integer.class, invited);
        return count == null ? 0 : count;
    }

    private UUID user(String label) {
        UUID id = UUID.randomUUID();
        String username = "r" + id.toString().replace("-", "").substring(0, 12);
        jdbc.update("""
                INSERT INTO users(id,email,password_hash,role,username,nickname,display_name,country_code,birth_date)
                VALUES(?,?,'x','APPLICANT',?,?,?,'KR','2000-01-01')
                """, id, username + "@referral.reward.it", username, username, label);
        return id;
    }
}
