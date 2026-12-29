package com.audition.platform.application.casting;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 캐스팅 1:1 메시지와 면접 일정 JDBC. 상태 변경은 버전 조건 UPDATE 로만 한다. */
@Component
public class CastingThreadStore {

    private final JdbcTemplate jdbc;

    public CastingThreadStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Message(
            UUID id,
            UUID offerId,
            UUID senderUserId,
            String senderRole,
            String body,
            String materialUrl,
            String materialLabel,
            Instant readAt,
            Instant createdAt) {
    }

    public record Schedule(
            UUID id,
            UUID offerId,
            UUID proposedByUserId,
            String mode,
            String displayTimezone,
            String meetingUrl,
            String venueAddress,
            String notes,
            String status,
            UUID confirmedSlotId,
            Instant confirmedAt,
            Instant cancelledAt,
            Instant createdAt,
            Instant updatedAt,
            int version) {
    }

    public record Slot(UUID id, UUID scheduleId, Instant startsAt, Instant endsAt) {
    }

    private static final RowMapper<Message> MESSAGE = (rs, i) -> new Message(
            rs.getObject("id", UUID.class),
            rs.getObject("offer_id", UUID.class),
            rs.getObject("sender_user_id", UUID.class),
            rs.getString("sender_role"),
            rs.getString("body"),
            rs.getString("material_url"),
            rs.getString("material_label"),
            ts(rs.getTimestamp("read_at")),
            ts(rs.getTimestamp("created_at")));

    private static final RowMapper<Schedule> SCHEDULE = (rs, i) -> new Schedule(
            rs.getObject("id", UUID.class),
            rs.getObject("offer_id", UUID.class),
            rs.getObject("proposed_by_user_id", UUID.class),
            rs.getString("mode"),
            rs.getString("display_timezone"),
            rs.getString("meeting_url"),
            rs.getString("venue_address"),
            rs.getString("notes"),
            rs.getString("status"),
            rs.getObject("confirmed_slot_id", UUID.class),
            ts(rs.getTimestamp("confirmed_at")),
            ts(rs.getTimestamp("cancelled_at")),
            ts(rs.getTimestamp("created_at")),
            ts(rs.getTimestamp("updated_at")),
            rs.getInt("version"));

    private static final RowMapper<Slot> SLOT = (rs, i) -> new Slot(
            rs.getObject("id", UUID.class),
            rs.getObject("schedule_id", UUID.class),
            ts(rs.getTimestamp("starts_at")),
            ts(rs.getTimestamp("ends_at")));

    public List<Message> messages(UUID offerId) {
        return jdbc.query("""
                SELECT id, offer_id, sender_user_id, sender_role, body, material_url, material_label, read_at, created_at
                FROM casting_thread_messages WHERE offer_id = ? ORDER BY created_at ASC, id ASC
                """, MESSAGE, offerId);
    }

    public UUID insertMessage(UUID offerId, UUID senderId, String role, CastingThreadRules.CleanMessage message) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO casting_thread_messages
                    (id, offer_id, sender_user_id, sender_role, body, material_url, material_label)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, offerId, senderId, role, message.body(), message.materialUrl(), message.materialLabel());
        return id;
    }

    public int markRead(UUID offerId, UUID readerId) {
        return jdbc.update("""
                UPDATE casting_thread_messages
                   SET read_at = NOW()
                 WHERE offer_id = ? AND sender_user_id <> ? AND read_at IS NULL
                """, offerId, readerId);
    }

    public List<Schedule> schedules(UUID offerId) {
        return jdbc.query("""
                SELECT id, offer_id, proposed_by_user_id, mode, display_timezone, meeting_url, venue_address, notes,
                       status, confirmed_slot_id, confirmed_at, cancelled_at, created_at, updated_at, version
                  FROM casting_interview_schedules WHERE offer_id = ? ORDER BY created_at DESC
                """, SCHEDULE, offerId);
    }

    public Optional<Schedule> lockSchedule(UUID scheduleId, UUID offerId) {
        List<Schedule> rows = jdbc.query("""
                SELECT id, offer_id, proposed_by_user_id, mode, display_timezone, meeting_url, venue_address, notes,
                       status, confirmed_slot_id, confirmed_at, cancelled_at, created_at, updated_at, version
                  FROM casting_interview_schedules
                 WHERE id = ? AND offer_id = ?
                 FOR UPDATE
                """, SCHEDULE, scheduleId, offerId);
        return rows.stream().findFirst();
    }

    public void lockOffer(UUID offerId) {
        jdbc.query("SELECT id FROM casting_offers WHERE id = ? FOR UPDATE", rs -> { }, offerId);
    }

    public boolean hasOpenSchedule(UUID offerId) {
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM casting_interview_schedules
                 WHERE offer_id = ? AND status IN ('PROPOSED', 'CONFIRMED', 'RESCHEDULE_REQUESTED')
                """, Integer.class, offerId);
        return n != null && n > 0;
    }

    public UUID insertSchedule(UUID offerId, UUID proposerId, CastingThreadRules.CleanSchedule clean) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO casting_interview_schedules
                    (id, offer_id, proposed_by_user_id, mode, display_timezone, meeting_url, venue_address, notes, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PROPOSED')
                """, id, offerId, proposerId, clean.mode(), clean.displayTimezone(), clean.meetingUrl(),
                clean.venueAddress(), clean.notes());
        insertSlots(id, clean.slots());
        return id;
    }

    public List<Slot> slotsFor(List<UUID> scheduleIds) {
        if (scheduleIds == null || scheduleIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", scheduleIds.stream().map(id -> "?").toList());
        return jdbc.query("""
                SELECT id, schedule_id, starts_at, ends_at
                  FROM casting_interview_slots
                 WHERE schedule_id IN (%s)
                 ORDER BY starts_at ASC
                """.formatted(placeholders), SLOT, scheduleIds.toArray());
    }

    public Optional<Slot> slot(UUID scheduleId, UUID slotId) {
        List<Slot> rows = jdbc.query("""
                SELECT id, schedule_id, starts_at, ends_at
                  FROM casting_interview_slots WHERE schedule_id = ? AND id = ?
                """, SLOT, scheduleId, slotId);
        return rows.stream().findFirst();
    }

    public boolean confirm(UUID scheduleId, UUID slotId, int version) {
        return jdbc.update("""
                UPDATE casting_interview_schedules
                   SET status = 'CONFIRMED', confirmed_slot_id = ?, confirmed_at = NOW(),
                       updated_at = NOW(), version = version + 1
                 WHERE id = ? AND status = 'PROPOSED' AND version = ?
                   AND EXISTS (
                       SELECT 1 FROM casting_interview_slots
                        WHERE id = ? AND schedule_id = ? AND starts_at > NOW()
                   )
                """, slotId, scheduleId, version, slotId, scheduleId) == 1;
    }

    public boolean requestReschedule(UUID scheduleId, int version) {
        return jdbc.update("""
                UPDATE casting_interview_schedules
                   SET status = 'RESCHEDULE_REQUESTED', updated_at = NOW(), version = version + 1
                 WHERE id = ? AND status = 'PROPOSED' AND version = ?
                """, scheduleId, version) == 1;
    }

    public boolean cancel(UUID scheduleId, int version) {
        return jdbc.update("""
                UPDATE casting_interview_schedules
                   SET status = 'CANCELLED', cancelled_at = NOW(), updated_at = NOW(), version = version + 1
                 WHERE id = ? AND version = ?
                   AND status IN ('PROPOSED', 'RESCHEDULE_REQUESTED', 'CONFIRMED')
                """, scheduleId, version) == 1;
    }

    public boolean replaceSlots(UUID scheduleId, int version, List<CastingThreadRules.CleanSlot> slots) {
        int updated = jdbc.update("""
                UPDATE casting_interview_schedules
                   SET status = 'PROPOSED', updated_at = NOW(), version = version + 1
                 WHERE id = ? AND version = ?
                   AND status IN ('PROPOSED', 'RESCHEDULE_REQUESTED')
                   AND confirmed_slot_id IS NULL
                """, scheduleId, version);
        if (updated != 1) {
            return false;
        }
        jdbc.update("DELETE FROM casting_interview_slots WHERE schedule_id = ?", scheduleId);
        insertSlots(scheduleId, slots);
        return true;
    }

    /** 제안이 닫히면 진행 중 일정을 취소한다. 확정 슬롯 참조는 이력으로 남긴다. */
    public int seal(UUID offerId) {
        return jdbc.update("""
                UPDATE casting_interview_schedules
                   SET status = 'CANCELLED', cancelled_at = COALESCE(cancelled_at, NOW()),
                       updated_at = NOW(), version = version + 1
                 WHERE offer_id = ? AND status <> 'CANCELLED'
                """, offerId);
    }

    private void insertSlots(UUID scheduleId, List<CastingThreadRules.CleanSlot> slots) {
        for (CastingThreadRules.CleanSlot slot : slots) {
            jdbc.update("""
                    INSERT INTO casting_interview_slots (id, schedule_id, starts_at, ends_at)
                    VALUES (?, ?, ?, ?)
                    """, UUID.randomUUID(), scheduleId, Timestamp.from(slot.startsAt()), Timestamp.from(slot.endsAt()));
        }
    }

    private static Instant ts(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
