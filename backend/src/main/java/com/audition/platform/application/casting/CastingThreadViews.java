package com.audition.platform.application.casting;

import java.time.Instant;
import java.util.List;

/** 1:1 스레드와 면접 일정 응답. 관리자 조회도 같은 모양을 쓴다. */
public final class CastingThreadViews {

    private CastingThreadViews() {
    }

    public record MessageView(
            String id,
            String senderUserId,
            String senderRole,
            String body,
            String materialUrl,
            String materialLabel,
            Instant readAt,
            Instant createdAt,
            boolean mine) {
    }

    public record SlotView(String id, Instant startsAt, Instant endsAt) {
    }

    public record ScheduleView(
            String id,
            String mode,
            String displayTimezone,
            String meetingUrl,
            String venueAddress,
            String notes,
            String status,
            String confirmedSlotId,
            Instant confirmedAt,
            Instant cancelledAt,
            Instant createdAt,
            Instant updatedAt,
            int version,
            List<SlotView> slots) {
    }

    public record Conversation(
            String offerId,
            String offerStatus,
            boolean writable,
            boolean minorApplicant,
            boolean guardianNoticeRequired,
            boolean contactRestricted,
            int unreadCount,
            List<MessageView> messages,
            List<ScheduleView> interviews) {
    }
}
