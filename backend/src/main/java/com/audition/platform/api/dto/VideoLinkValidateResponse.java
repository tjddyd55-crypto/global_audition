package com.audition.platform.api.dto;

import com.audition.platform.application.media.VideoMetadataSnapshot;

import java.time.Instant;

public record VideoLinkValidateResponse(
        String status,
        String reason,
        String provider,
        String normalizedUrl,
        String thumbnailUrl,
        String title,
        Integer durationSeconds,
        Instant checkedAt
) {
    public static VideoLinkValidateResponse from(VideoMetadataSnapshot snapshot) {
        return new VideoLinkValidateResponse(
                snapshot.status().name(),
                snapshot.reason(),
                snapshot.provider() == null ? null : snapshot.provider().name(),
                snapshot.normalizedUrl(),
                snapshot.thumbnailUrl(),
                snapshot.title(),
                snapshot.durationSeconds(),
                snapshot.checkedAt());
    }
}
