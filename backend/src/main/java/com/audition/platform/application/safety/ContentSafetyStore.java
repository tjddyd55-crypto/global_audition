package com.audition.platform.application.safety;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class ContentSafetyStore {

    private final JdbcTemplate jdbc;

    public ContentSafetyStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record ContentReport(
            UUID id,
            String targetType,
            UUID targetId,
            UUID subjectUserId,
            UUID reporterUserId,
            String reason,
            String detail,
            String status,
            String resolutionNote,
            UUID handledBy,
            Instant handledAt,
            Instant createdAt) {
    }

    public boolean isBlocked(UUID viewerId, UUID subjectUserId) {
        if (viewerId == null || subjectUserId == null || viewerId.equals(subjectUserId)) {
            return false;
        }
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM user_blocks
                WHERE blocker_user_id = ? AND blocked_user_id = ?
                """, Integer.class, viewerId, subjectUserId);
        return n != null && n > 0;
    }

    public List<UUID> blockedSubjectIds(UUID viewerId) {
        if (viewerId == null) {
            return List.of();
        }
        return jdbc.query(
                "SELECT blocked_user_id FROM user_blocks WHERE blocker_user_id = ?",
                (rs, i) -> rs.getObject(1, UUID.class),
                viewerId);
    }

    public void block(UUID blockerId, UUID blockedId) {
        jdbc.update("""
                INSERT INTO user_blocks (id, blocker_user_id, blocked_user_id) VALUES (?, ?, ?)
                ON CONFLICT (blocker_user_id, blocked_user_id) DO NOTHING
                """, UUID.randomUUID(), blockerId, blockedId);
    }

    public int unblock(UUID blockerId, UUID blockedId) {
        return jdbc.update("DELETE FROM user_blocks WHERE blocker_user_id = ? AND blocked_user_id = ?",
                blockerId, blockedId);
    }

    public UUID report(
            String targetType,
            UUID targetId,
            UUID subjectUserId,
            UUID reporterUserId,
            String reason,
            String detail) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO content_reports
                (id, target_type, target_id, subject_user_id, reporter_user_id, reason, detail)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, targetType, targetId, subjectUserId, reporterUserId, reason, detail);
        return id;
    }

    public List<ContentReport> reports(String status) {
        String sql = """
                SELECT id, target_type, target_id, subject_user_id, reporter_user_id, reason, detail,
                       status, resolution_note, handled_by, handled_at, created_at
                FROM content_reports
                """ + (status != null ? " WHERE status = ?" : "") + " ORDER BY created_at DESC LIMIT 400";
        List<Object> args = new ArrayList<>();
        if (status != null) {
            args.add(status);
        }
        return jdbc.query(sql, (rs, i) -> new ContentReport(
                rs.getObject("id", UUID.class),
                rs.getString("target_type"),
                rs.getObject("target_id", UUID.class),
                rs.getObject("subject_user_id", UUID.class),
                rs.getObject("reporter_user_id", UUID.class),
                rs.getString("reason"),
                rs.getString("detail"),
                rs.getString("status"),
                rs.getString("resolution_note"),
                rs.getObject("handled_by", UUID.class),
                ts(rs, "handled_at"),
                ts(rs, "created_at")), args.toArray());
    }

    public Optional<ContentReport> findReport(UUID id) {
        return reports(null).stream().filter(r -> r.id().equals(id)).findFirst();
    }

    public int resolveReport(UUID id, String status, String note, UUID admin) {
        return jdbc.update("""
                UPDATE content_reports
                SET status = ?, resolution_note = ?, handled_by = ?, handled_at = NOW()
                WHERE id = ? AND status = 'OPEN'
                """, status, note, admin, id);
    }

    private static Instant ts(java.sql.ResultSet rs, String col) throws java.sql.SQLException {
        java.sql.Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toInstant();
    }
}