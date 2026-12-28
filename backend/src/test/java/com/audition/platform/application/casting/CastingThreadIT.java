package com.audition.platform.application.casting;

import com.audition.platform.application.me.MeNotificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 캐스팅 1:1 스레드 권한, 읽음, 면접 슬롯 확정, 알림. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.youtube.oembed-check.enabled=false",
        "app.casting.sweep.enabled=false",
})
class CastingThreadIT {

    private static final String DOMAIN = "@casting.thread.test";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CastingService casting;
    @Autowired private CastingThreadService threads;
    @Autowired private CastingAdminService admin;
    @Autowired private MeNotificationService inbox;

    @org.junit.jupiter.api.BeforeEach
    void seedCountry() {
        jdbc.update("""
                INSERT INTO countries (code, name, status, default_currency)
                VALUES ('KR', 'Korea', 'ACTIVE', 'KRW')
                ON CONFLICT (code) DO NOTHING
                """);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        String users = "(SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "')";
        jdbc.update("DELETE FROM admin_logs WHERE admin_id IN " + users);
        jdbc.update("DELETE FROM user_notification_settings WHERE user_id IN " + users);
        jdbc.update("DELETE FROM user_notifications WHERE user_id IN " + users);
        jdbc.update("DELETE FROM casting_reports WHERE reporter_user_id IN " + users);
        jdbc.update("DELETE FROM casting_agency_blocks WHERE talent_user_id IN " + users + " OR agency_user_id IN " + users);
        jdbc.update("DELETE FROM casting_offers WHERE agency_user_id IN " + users + " OR talent_user_id IN " + users);
        jdbc.update("DELETE FROM crm_agencies WHERE linked_user_id IN " + users);
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
    }

    @Test
    void onlyParticipantsCanReadAndPostAndReadReceiptsStick() {
        UUID agency = agency("thrAg");
        UUID otherAgency = agency("thrAg2");
        UUID adult = talent("thrTal", "1994-04-01");
        UUID stranger = talent("thrStr", "1993-01-01");
        UUID offerId = send(agency, adult);

        as(stranger, "ROLE_APPLICANT");
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> threads.conversation(offerId, CastingThreadService.APPLICANT));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        assertEquals("CASTING_THREAD_FORBIDDEN", forbidden.getReason());

        as(otherAgency, "ROLE_AGENCY");
        assertEquals("CASTING_THREAD_FORBIDDEN", assertThrows(ResponseStatusException.class,
                () -> threads.post(offerId, CastingThreadService.AGENCY, "몰래", null, null)).getReason());
        assertEquals("OFFER_NOT_FOUND", assertThrows(ResponseStatusException.class,
                () -> threads.conversation(UUID.randomUUID(), CastingThreadService.AGENCY)).getReason());

        as(agency, "ROLE_AGENCY");
        var posted = threads.post(offerId, CastingThreadService.AGENCY, "오디션 안내입니다", "https://example.com/score.pdf", "악보");
        assertEquals(1, posted.messages().size());
        assertNull(posted.messages().get(0).readAt());
        assertTrue(posted.messages().get(0).mine());
        assertEquals("MATERIAL_URL_INVALID", assertThrows(ResponseStatusException.class,
                () -> threads.post(offerId, CastingThreadService.AGENCY, "bad", "javascript:alert(1)", null)).getReason());

        as(adult, "ROLE_APPLICANT");
        var unread = threads.conversation(offerId, CastingThreadService.APPLICANT);
        assertEquals(1, unread.unreadCount());
        assertFalse(unread.messages().get(0).mine());
        assertNull(unread.messages().get(0).readAt());
        assertTrue(inbox.listMine().stream().anyMatch(n -> "castingThreadMessageTitle".equals(n.getTitleKey())));
        var read = threads.markRead(offerId, CastingThreadService.APPLICANT);
        assertNotNull(read.messages().get(0).readAt());
        assertEquals(0, read.unreadCount());
        threads.post(offerId, CastingThreadService.APPLICANT, "확인했습니다", null, null);

        as(agency, "ROLE_AGENCY");
        var agencyView = threads.markRead(offerId, CastingThreadService.AGENCY);
        assertNotNull(agencyView.messages().get(0).readAt(), "지원자가 읽은 기획사 메시지는 그대로 읽음");
        assertNotNull(agencyView.messages().get(1).readAt(), "기획사가 지원자 메시지를 읽음 처리");
    }

    @Test
    void minorThreadFlagsGuardianNoticeAndRejectsContactText() {
        UUID agency = agency("thrAgM");
        UUID teen = talent("thrTeen", LocalDate.now().minusYears(15).toString());
        UUID offerId = send(agency, teen);

        as(agency, "ROLE_AGENCY");
        var view = threads.conversation(offerId, CastingThreadService.AGENCY);
        assertTrue(view.minorApplicant());
        assertTrue(view.guardianNoticeRequired());
        assertTrue(view.contactRestricted());
        assertEquals("MINOR_CONTACT_TEXT", assertThrows(ResponseStatusException.class,
                () -> threads.post(offerId, CastingThreadService.AGENCY, "카톡 teen@mail.com 으로", null, null)).getReason());
        var posted = threads.post(offerId, CastingThreadService.AGENCY, "플랫폼 안에서만 안내합니다", "https://example.com/guide", null);
        assertEquals(1, posted.messages().size());
        assertEquals("MINOR_CONTACT_TEXT", assertThrows(ResponseStatusException.class,
                () -> threads.post(offerId, CastingThreadService.AGENCY, "자료입니다", "https://example.com/guide", "메일 teen@mail.com")).getReason());
    }

    @Test
    void proposeAfterWithdrawDoesNotOpenANewInterview() {
        UUID agency = agency("thrAgW");
        UUID adult = talent("thrTalW", "1990-06-01");
        UUID offerId = send(agency, adult);
        as(agency, "ROLE_AGENCY");
        casting.withdraw(offerId, null);
        Instant start = Instant.now().plus(Duration.ofDays(2));
        assertEquals("THREAD_CLOSED", assertThrows(ResponseStatusException.class,
                () -> threads.propose(offerId, "OFFLINE", "Asia/Seoul", null, "서울 연습실", null,
                        List.of(new CastingThreadRules.SlotInput(start, start.plus(Duration.ofHours(1)))))).getReason());
        Integer open = jdbc.queryForObject("""
                SELECT COUNT(*) FROM casting_interview_schedules
                 WHERE offer_id = ? AND status <> 'CANCELLED'
                """, Integer.class, offerId);
        assertEquals(0, open);
    }

    @Test
    void slotConfirmationIsAtomicAndClosedOffersCancelTheSchedule() throws Exception {
        UUID agency = agency("thrAgS");
        UUID adult = talent("thrTalS", "1992-02-02");
        UUID offerId = send(agency, adult);
        as(agency, "ROLE_AGENCY");
        Instant start = Instant.now().plus(Duration.ofDays(3));
        var proposed = threads.propose(offerId, "ONLINE", "Asia/Seoul", "https://meet.example.com/room", null, "준비물 없음",
                List.of(new CastingThreadRules.SlotInput(start, start.plus(Duration.ofHours(1))),
                        new CastingThreadRules.SlotInput(start.plus(Duration.ofHours(3)), start.plus(Duration.ofHours(4)))));
        var schedule = proposed.interviews().get(0);
        assertEquals("PROPOSED", schedule.status());
        assertEquals(2, schedule.slots().size());
        UUID scheduleId = UUID.fromString(schedule.id());
        UUID first = UUID.fromString(schedule.slots().get(0).id());
        UUID second = UUID.fromString(schedule.slots().get(1).id());

        as(adult, "ROLE_APPLICANT");
        assertTrue(inbox.listMine().stream().anyMatch(n -> "castingInterviewProposedTitle".equals(n.getTitleKey())));
        List<String> raced = confirmTogether(adult, offerId, scheduleId, first, second);
        assertEquals(1, raced.stream().filter("ok"::equals).count());
        assertTrue(raced.contains("INTERVIEW_ALREADY_CONFIRMED"));

        as(adult, "ROLE_APPLICANT");
        var confirmed = threads.conversation(offerId, CastingThreadService.APPLICANT);
        assertEquals("CONFIRMED", confirmed.interviews().get(0).status());
        assertNotNull(confirmed.interviews().get(0).confirmedSlotId());
        assertEquals("INTERVIEW_ALREADY_CONFIRMED", assertThrows(ResponseStatusException.class,
                () -> threads.requestReschedule(offerId, scheduleId)).getReason());

        as(agency, "ROLE_AGENCY");
        assertTrue(inbox.listMine().stream().anyMatch(n -> "castingInterviewConfirmedTitle".equals(n.getTitleKey())));
        var cancelled = threads.cancel(offerId, scheduleId);
        assertEquals("CANCELLED", cancelled.interviews().get(0).status());

        as(adult, "ROLE_APPLICANT");
        assertEquals("INTERVIEW_NOT_OPEN", assertThrows(ResponseStatusException.class,
                () -> threads.confirm(offerId, scheduleId, first)).getReason());
        assertTrue(inbox.listMine().stream().anyMatch(n -> "castingInterviewCancelledTitle".equals(n.getTitleKey())));

        as(agency, "ROLE_AGENCY");
        Instant later = Instant.now().plus(Duration.ofDays(4));
        var again = threads.propose(offerId, "OFFLINE", "Asia/Seoul", null, "서울 연습실", null,
                List.of(new CastingThreadRules.SlotInput(later, later.plus(Duration.ofMinutes(40)))));
        UUID againId = UUID.fromString(again.interviews().stream().filter(s -> "PROPOSED".equals(s.status())).findFirst().orElseThrow().id());
        as(adult, "ROLE_APPLICANT");
        var asked = threads.requestReschedule(offerId, againId);
        assertEquals("RESCHEDULE_REQUESTED", asked.interviews().stream().filter(s -> s.id().equals(againId.toString())).findFirst().orElseThrow().status());
        as(agency, "ROLE_AGENCY");
        assertTrue(inbox.listMine().stream().anyMatch(n -> "castingInterviewRescheduleRequestedTitle".equals(n.getTitleKey())));
        Instant moved = Instant.now().plus(Duration.ofDays(5));
        var replaced = threads.replaceSlots(offerId, againId, List.of(new CastingThreadRules.SlotInput(moved, moved.plus(Duration.ofHours(1)))));
        assertEquals("PROPOSED", replaced.interviews().stream().filter(s -> s.id().equals(againId.toString())).findFirst().orElseThrow().status());

        casting.withdraw(offerId, null);
        String status = jdbc.queryForObject("SELECT status FROM casting_interview_schedules WHERE id = ?", String.class, againId);
        assertEquals("CANCELLED", status);
    }

    @Test
    void offerPreferenceSkipsInAppDispatchAndAdminAuditDoesNotMarkRead() {
        UUID agency = agency("thrAgN");
        UUID adult = talent("thrTalN", "1991-01-01");
        UUID hq = user("thrHq", "SUPER_ADMIN", "1980-01-01");
        UUID offerId = send(agency, adult);
        jdbc.update("INSERT INTO user_notification_settings (user_id, offers) VALUES (?, FALSE)", adult);

        as(agency, "ROLE_AGENCY");
        threads.post(offerId, CastingThreadService.AGENCY, "알림 끈 지원자", null, null);
        Integer notices = jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_notifications WHERE user_id = ? AND notification_type = 'CASTING_THREAD_MESSAGE'",
                Integer.class, adult);
        assertEquals(0, notices);

        as(hq, "ROLE_SUPER_ADMIN");
        var audited = admin.auditThread(offerId);
        assertEquals(1, audited.messages().size());
        assertFalse(audited.messages().get(0).mine());
        assertNull(jdbc.queryForObject("SELECT read_at FROM casting_thread_messages WHERE offer_id = ?", java.sql.Timestamp.class, offerId));
        Integer logs = jdbc.queryForObject(
                "SELECT COUNT(*) FROM admin_logs WHERE admin_id = ? AND action = 'CASTING_THREAD_AUDITED'", Integer.class, hq);
        assertEquals(1, logs);

        as(adult, "ROLE_APPLICANT");
        assertEquals("HQ_ONLY", assertThrows(ResponseStatusException.class,
                () -> admin.auditThread(offerId)).getReason());
    }

    private List<String> confirmTogether(UUID adult, UUID offerId, UUID scheduleId, UUID first, UUID second) throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<String> left = pool.submit(() -> confirmOne(adult, offerId, scheduleId, first, ready, start));
            Future<String> right = pool.submit(() -> confirmOne(adult, offerId, scheduleId, second, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            return List.of(left.get(10, TimeUnit.SECONDS), right.get(10, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    private String confirmOne(UUID adult, UUID offerId, UUID scheduleId, UUID slotId, CountDownLatch ready, CountDownLatch start)
            throws Exception {
        as(adult, "ROLE_APPLICANT");
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            return "timeout";
        }
        try {
            threads.confirm(offerId, scheduleId, slotId);
            return "ok";
        } catch (ResponseStatusException ex) {
            return ex.getReason();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private UUID send(UUID agency, UUID talent) {
        as(agency, "ROLE_AGENCY");
        return UUID.fromString(casting.send(new CastingRules.OfferInput(talent, null, "[IT] 스레드", "PROJECT", "VOCAL",
                "함께하고 싶습니다.", "KR", "Seoul", null, "TBD", null, null, null, false, "ko")).id());
    }

    private UUID agency(String nick) {
        UUID id = user(nick, "AGENCY", null);
        jdbc.update("""
                INSERT INTO crm_agencies (id, country_code, display_name, stage, approval_state, linked_user_id)
                VALUES (?, 'KR', ?, 'ACTIVE', 'APPROVED', ?)
                """, UUID.randomUUID(), "[IT] " + nick, id);
        return id;
    }

    private UUID talent(String nick, String birth) {
        UUID id = user(nick, "APPLICANT", birth);
        jdbc.update("""
                UPDATE users SET is_channel_public = TRUE, talent_search_visible = TRUE, casting_offers_enabled = TRUE,
                       channel_categories = '{VOCAL}' WHERE id = ?
                """, id);
        return id;
    }

    private UUID user(String nick, String role, String birth) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, name, country_code, birth_date)
                VALUES (?, ?, 'x', ?, ?, ?, ?, '실명테스트', 'KR', ?::date)
                """, id, nick.toLowerCase() + DOMAIN, role, nick.toLowerCase() + id.toString().substring(0, 6), nick, nick, birth);
        return id;
    }

    private static void as(UUID id, String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, null, List.of(new SimpleGrantedAuthority(role))));
    }
}
