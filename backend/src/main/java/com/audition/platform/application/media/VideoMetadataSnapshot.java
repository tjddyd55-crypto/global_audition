package com.audition.platform.application.media;

import java.time.Instant;

public record VideoMetadataSnapshot(
        VideoValidationStatus status,
        String reason,
        VideoProvider provider,
        String normalizedUrl,
        String thumbnailUrl,
        String title,
        Integer durationSeconds,
        Instant checkedAt
) {
    public boolean unavailable() {
        return status == VideoValidationStatus.UNAVAILABLE || status == VideoValidationStatus.UNSUPPORTED;
    }
}
