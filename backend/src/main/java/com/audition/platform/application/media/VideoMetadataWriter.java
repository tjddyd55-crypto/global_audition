package com.audition.platform.application.media;

import com.audition.platform.domain.audition.ApplicationVideo;
import com.audition.platform.domain.channel.ChannelVideo;
import org.springframework.stereotype.Component;

@Component
public class VideoMetadataWriter {

    public void apply(ApplicationVideo video, VideoMetadataSnapshot snapshot) {
        video.setProvider(name(snapshot.provider()));
        video.setNormalizedUrl(snapshot.normalizedUrl());
        video.setValidationStatus(snapshot.status().name());
        video.setValidationReason(snapshot.reason());
        video.setDurationSeconds(snapshot.durationSeconds());
        video.setLastCheckedAt(snapshot.checkedAt());
        if (snapshot.thumbnailUrl() != null && !snapshot.thumbnailUrl().isBlank()) {
            video.setThumbnailUrl(snapshot.thumbnailUrl());
        }
        if (shouldReplaceTitle(video.getTitle(), snapshot.title())) {
            video.setTitle(snapshot.title());
        }
    }

    public void apply(ChannelVideo video, VideoMetadataSnapshot snapshot) {
        video.setProvider(name(snapshot.provider()));
        video.setNormalizedUrl(snapshot.normalizedUrl());
        video.setValidationStatus(snapshot.status().name());
        video.setValidationReason(snapshot.reason());
        video.setDurationSeconds(snapshot.durationSeconds());
        video.setLastCheckedAt(snapshot.checkedAt());
        if (snapshot.thumbnailUrl() != null && !snapshot.thumbnailUrl().isBlank()
                && (video.getThumbnailUrl() == null || video.getThumbnailUrl().isBlank())) {
            video.setThumbnailUrl(snapshot.thumbnailUrl());
        }
        video.setEmbedStatus(embedStatus(snapshot.status()));
        video.setEmbedCheckedAt(snapshot.checkedAt());
    }

    private static boolean shouldReplaceTitle(String current, String extracted) {
        if (extracted == null || extracted.isBlank()) return false;
        return current == null || current.isBlank() || "Audition Video".equals(current);
    }

    private static String embedStatus(VideoValidationStatus status) {
        return switch (status) {
            case VERIFIED -> "OK";
            case UNAVAILABLE -> "NOT_FOUND";
            case UNSUPPORTED -> "RESTRICTED";
            case UNVERIFIED -> "UNKNOWN";
        };
    }

    private static String name(VideoProvider provider) {
        return provider == null ? VideoProvider.UNKNOWN.name() : provider.name();
    }
}
