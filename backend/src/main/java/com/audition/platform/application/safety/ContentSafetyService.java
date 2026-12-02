package com.audition.platform.application.safety;

import com.audition.platform.domain.channel.ChannelVideo;
import com.audition.platform.domain.channel.ChannelVideoComment;
import com.audition.platform.domain.channel.ChannelVideoCommentRepository;
import com.audition.platform.domain.channel.ChannelVideoRepository;
import com.audition.platform.domain.comment.ApplicationComment;
import com.audition.platform.domain.comment.ApplicationCommentRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ContentSafetyService {

    public static final Set<String> REPORT_REASONS = Set.of(
            "SPAM", "FRAUD", "HARASSMENT", "INAPPROPRIATE", "HATE", "VIOLENCE", "OTHER");
    public static final Set<String> RESOLVE_STATUSES = Set.of("HIDDEN", "DELETED", "DISMISSED");

    private final ContentSafetyStore store;
    private final ChannelVideoRepository channelVideoRepository;
    private final ChannelVideoCommentRepository channelVideoCommentRepository;
    private final ApplicationCommentRepository applicationCommentRepository;
    private final JdbcTemplate jdbc;

    public ContentSafetyService(
            ContentSafetyStore store,
            ChannelVideoRepository channelVideoRepository,
            ChannelVideoCommentRepository channelVideoCommentRepository,
            ApplicationCommentRepository applicationCommentRepository,
            JdbcTemplate jdbc) {
        this.store = store;
        this.channelVideoRepository = channelVideoRepository;
        this.channelVideoCommentRepository = channelVideoCommentRepository;
        this.applicationCommentRepository = applicationCommentRepository;
        this.jdbc = jdbc;
    }

    @Transactional
    public UUID reportContent(String targetType, UUID targetId, String reason, String detail, boolean blockSubject) {
        UUID reporter = requireUser();
        String normalizedType = normalizeTargetType(targetType);
        String normalizedReason = normalizeReason(reason);
        SubjectRef subject = resolveSubject(normalizedType, targetId);
        if (subject.userId().equals(reporter)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "자신의 콘텐츠는 신고할 수 없습니다.");
        }
        if (blockSubject) {
            store.block(reporter, subject.userId());
        }
        return store.report(normalizedType, targetId, subject.userId(), reporter, normalizedReason, trimDetail(detail));
    }

    @Transactional
    public void blockUser(UUID blockedUserId) {
        UUID blocker = requireUser();
        if (blocker.equals(blockedUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "자기 자신을 차단할 수 없습니다.");
        }
        store.block(blocker, blockedUserId);
    }

    @Transactional
    public void unblockUser(UUID blockedUserId) {
        UUID blocker = requireUser();
        store.unblock(blocker, blockedUserId);
    }

    @Transactional(readOnly = true)
    public List<UUID> myBlocks() {
        return store.blockedSubjectIds(requireUser());
    }

    @Transactional(readOnly = true)
    public boolean viewerBlocks(UUID viewerId, UUID subjectUserId) {
        return store.isBlocked(viewerId, subjectUserId);
    }

    @Transactional(readOnly = true)
    public List<ContentSafetyStore.ContentReport> adminReports(String status) {
        requireHq();
        return store.reports(status == null || status.isBlank() ? null : status.trim().toUpperCase(Locale.ROOT));
    }

    @Transactional
    public void resolveReport(UUID reportId, String status, String note) {
        UUID admin = requireHq();
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!RESOLVE_STATUSES.contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "처리 상태가 올바르지 않습니다.");
        }
        ContentSafetyStore.ContentReport report = store.findReport(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "신고를 찾을 수 없습니다."));
        if (!"OPEN".equals(report.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 처리된 신고입니다.");
        }
        int updated = store.resolveReport(reportId, normalized, trimDetail(note), admin);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "신고를 처리할 수 없습니다.");
        }
        if ("HIDDEN".equals(normalized) || "DELETED".equals(normalized)) {
            applyModeration(report, "DELETED".equals(normalized));
        }
    }

    private void applyModeration(ContentSafetyStore.ContentReport report, boolean hardDelete) {
        switch (report.targetType()) {
            case "CHANNEL_VIDEO" -> {
                if (hardDelete) {
                    jdbc.update("UPDATE channel_videos SET moderation_hidden = TRUE WHERE id = ?", report.targetId());
                } else {
                    jdbc.update("UPDATE channel_videos SET moderation_hidden = TRUE WHERE id = ?", report.targetId());
                }
            }
            case "CHANNEL_VIDEO_COMMENT" -> {
                if (hardDelete) {
                    channelVideoCommentRepository.deleteById(report.targetId());
                } else {
                    jdbc.update("""
                            UPDATE channel_video_comments SET body = '[hidden]'
                            WHERE id = ?
                            """, report.targetId());
                }
            }
            case "APPLICATION_COMMENT" -> {
                if (hardDelete) {
                    applicationCommentRepository.deleteById(report.targetId());
                } else {
                    jdbc.update("""
                            UPDATE application_comments SET body = '[hidden]'
                            WHERE id = ?
                            """, report.targetId());
                }
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "알 수 없는 신고 대상입니다.");
        }
    }

    private record SubjectRef(UUID userId) {
    }

    private SubjectRef resolveSubject(String targetType, UUID targetId) {
        return switch (targetType) {
            case "CHANNEL_VIDEO" -> {
                ChannelVideo video = channelVideoRepository.findById(targetId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "영상을 찾을 수 없습니다."));
                yield new SubjectRef(video.getOwnerId());
            }
            case "CHANNEL_VIDEO_COMMENT" -> {
                ChannelVideoComment comment = channelVideoCommentRepository.findById(targetId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."));
                yield new SubjectRef(comment.getUserId());
            }
            case "APPLICATION_COMMENT" -> {
                ApplicationComment comment = applicationCommentRepository.findById(targetId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없습니다."));
                yield new SubjectRef(comment.getUserId());
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "신고 대상 유형이 올바르지 않습니다.");
        };
    }

    private static String normalizeTargetType(String raw) {
        String t = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("CHANNEL_VIDEO", "CHANNEL_VIDEO_COMMENT", "APPLICATION_COMMENT").contains(t)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "신고 대상 유형이 올바르지 않습니다.");
        }
        return t;
    }

    private static String normalizeReason(String raw) {
        String r = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!REPORT_REASONS.contains(r)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "신고 사유가 올바르지 않습니다.");
        }
        return r;
    }

    private static String trimDetail(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        return t.isEmpty() ? null : t.length() > 4000 ? t.substring(0, 4000) : t;
    }

    private static UUID requireUser() {
        UUID id = SecurityUtils.getCurrentUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return id;
    }

    private static UUID requireHq() {
        UUID id = requireUser();
        if (!SecurityUtils.hasRole("SUPER_ADMIN") && !SecurityUtils.hasRole("GLOBAL_SUPER_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "접근 권한이 없습니다.");
        }
        return id;
    }
}