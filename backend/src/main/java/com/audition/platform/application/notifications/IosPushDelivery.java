package com.audition.platform.application.notifications;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 인앱 알림을 iOS APNs 로 보낸다. 자격 증명이 없으면 대기열만 쌓고 성공으로 표시하지 않는다.
 */
@Service
@ConditionalOnProperty(name = "app.ios-push.enabled", havingValue = "true")
public class IosPushDelivery {
    private static final Logger log = LoggerFactory.getLogger(IosPushDelivery.class);

    private final JdbcTemplate jdbc;
    private final NotificationSettingsService settings;
    private final ApnsClient apns;
    private final ApnsCredentials credentials;
    private final AtomicBoolean loggedMissing = new AtomicBoolean();

    public IosPushDelivery(
            JdbcTemplate jdbc,
            NotificationSettingsService settings,
            ApnsClient apns,
            @Value("${app.ios-push.key-id:}") String keyId,
            @Value("${app.ios-push.team-id:}") String teamId,
            @Value("${app.ios-push.bundle-id:com.globalaudition.app}") String bundleId,
            @Value("${app.ios-push.private-key:}") String privateKey,
            @Value("${app.ios-push.production:false}") boolean production) {
        this.jdbc = jdbc;
        this.settings = settings;
        this.apns = apns;
        this.credentials = new ApnsCredentials(keyId, teamId, bundleId, privateKey, production);
        if (!this.credentials.complete()) {
            log.warn("event=ios_push_enabled_without_credentials delivery=fail_closed");
        }
    }

    @Scheduled(fixedDelayString = "${app.ios-push.poll-ms:60000}")
    public void process() {
        enqueue();
        if (!credentials.complete()) {
            if (loggedMissing.compareAndSet(false, true)) {
                log.warn("event=ios_push_skip reason=apns_credentials_missing");
            }
            return;
        }
        for (int i = 0; i < 20; i++) {
            List<Delivery> rows = claim();
            if (rows.isEmpty()) {
                return;
            }
            deliver(rows.get(0));
        }
    }

    private void enqueue() {
        jdbc.update("""
                WITH events AS (
                    SELECT id, user_id, notification_type AS kind, link, created_at
                      FROM user_notifications
                     WHERE created_at > NOW() - INTERVAL '1 day'
                       AND notification_type IN ('APPLICATION_RESULT','CASTING_OFFER_NEW','CASTING_OFFER_ACCEPTED',
                                                 'CASTING_OFFER_DECLINED','CASTING_OFFER_WITHDRAWN','SAVED_AUDITION_DEADLINE',
                                                 'NEW_MATCHING_AUDITION','AGENCY_APPLICATION_NEW','AGENCY_APPLICATION_APPROVED',
                                                 'AGENCY_APPLICATION_REJECTED','AGENCY_APPLICATION_SUPPLEMENT','AGENCY_APPLICATION_SUSPENDED')
                    UNION ALL
                    SELECT n.id, a.applicant_id, n.notification_type, '/applications/' || a.id, n.created_at
                      FROM audition_round_notifications n JOIN applications a ON a.id = n.application_id
                     WHERE n.channel='IN_APP' AND n.notification_type IN ('PASS_NOTICE','FAIL_NOTICE','FINAL_NOTICE')
                       AND n.created_at > NOW() - INTERVAL '1 day'
                    UNION ALL
                    SELECT n.id, a.applicant_id, n.notification_type, '/applications/' || a.id, n.created_at
                      FROM audition_round_notifications n JOIN applications a ON a.audition_id=n.audition_id
                     WHERE n.channel='IN_APP' AND n.notification_type='ROUND_OPEN' AND n.application_id IS NULL
                       AND n.created_at > NOW() - INTERVAL '1 day'
                )
                INSERT INTO ios_push_deliveries (installation_id,user_id,notification_id,kind,link,expires_at)
                SELECT p.id, e.user_id, e.id, e.kind, e.link, e.created_at + INTERVAL '1 day'
                  FROM events e
                  JOIN ios_push_installations p ON p.user_id=e.user_id AND p.active AND p.registered_at<=e.created_at
                  JOIN users u ON u.id=p.user_id AND u.account_status='ACTIVE'
                 WHERE e.link LIKE '/%' AND p.refreshed_at > NOW() - INTERVAL '30 days'
                   AND NOT EXISTS (SELECT 1 FROM ios_push_deliveries d WHERE d.installation_id=p.id AND d.notification_id=e.id)
                 ORDER BY e.created_at
                 LIMIT 200
                ON CONFLICT DO NOTHING
                """);
    }

    private List<Delivery> claim() {
        return jdbc.query("""
                WITH head AS (
                    SELECT d.installation_id,d.notification_id,p.apns_token,p.locale
                      FROM ios_push_deliveries d
                      JOIN ios_push_installations p ON p.id=d.installation_id AND p.user_id=d.user_id AND p.active
                      JOIN users u ON u.id=d.user_id AND u.account_status='ACTIVE'
                     WHERE d.status='PENDING' AND d.next_attempt<=NOW() AND d.expires_at>NOW()
                       AND p.refreshed_at > NOW()-INTERVAL '30 days'
                     ORDER BY d.next_attempt LIMIT 1 FOR UPDATE OF d SKIP LOCKED
                )
                UPDATE ios_push_deliveries d
                   SET next_attempt=NOW()+INTERVAL '2 minutes', attempts=attempts+1
                  FROM head h
                 WHERE d.installation_id=h.installation_id AND d.notification_id=h.notification_id
                RETURNING d.*,h.apns_token,h.locale
                """, (rs, row) -> new Delivery(
                rs.getObject("installation_id", UUID.class), rs.getObject("user_id", UUID.class),
                rs.getObject("notification_id", UUID.class), rs.getString("kind"), rs.getString("link"),
                rs.getString("apns_token"), rs.getString("locale"), rs.getInt("attempts")));
    }

    private void deliver(Delivery row) {
        if (row.attempts > 4 || !settings.get(row.userId).allows(row.kind)) {
            finish(row, "FAILED", null, "LIMIT_OR_DISABLED");
            return;
        }
        ApnsClient.Result result = apns.send(credentials, row.token, payload(row));
        apply(row, result);
    }

    private void apply(Delivery row, ApnsClient.Result result) {
        switch (result.kind()) {
            case DELIVERED -> finish(row, "DELIVERED", result.apnsId(), null);
            case UNREGISTERED -> {
                jdbc.update("UPDATE ios_push_installations SET active=FALSE WHERE id=? AND user_id=? AND apns_token=?",
                        row.installationId, row.userId, row.token);
                finish(row, "FAILED", null, result.errorCode());
            }
            case DISABLED, RETRY -> jdbc.update("""
                    UPDATE ios_push_deliveries SET next_attempt=NOW()+INTERVAL '2 minutes', error_code=?
                     WHERE installation_id=? AND notification_id=?
                    """, result.errorCode(), row.installationId, row.notificationId);
            case FAILED -> finish(row, "FAILED", null, result.errorCode());
        }
    }

    private Map<String, Object> payload(Delivery row) {
        return Map.of(
                "aps", Map.of(
                        "alert", Map.of("title", "GLOBAL AUDITION", "body", genericBody(row.locale)),
                        "sound", "default"),
                "notificationId", row.notificationId.toString(),
                "recipient", row.userId.toString(),
                "link", row.link);
    }

    private void finish(Delivery row, String status, String apnsId, String code) {
        jdbc.update("""
                UPDATE ios_push_deliveries SET status=?, apns_id=?, error_code=?
                 WHERE installation_id=? AND notification_id=?
                """, status, apnsId, code, row.installationId, row.notificationId);
    }

    static String genericBody(String locale) {
        return switch (locale) {
            case "ko" -> "새 알림이 도착했습니다.";
            case "mn" -> "Шинэ мэдэгдэл ирлээ.";
            case "km" -> "មានការជូនដំណឹងថ្មី។";
            case "uz" -> "Yangi bildirishnoma keldi.";
            case "zh-CN" -> "您有一条新通知。";
            case "zh-TW" -> "您有一則新通知。";
            case "ja" -> "新しいお知らせが届きました。";
            default -> "You have a new notification.";
        };
    }

    private record Delivery(UUID installationId, UUID userId, UUID notificationId, String kind, String link,
                            String token, String locale, int attempts) {}
}
