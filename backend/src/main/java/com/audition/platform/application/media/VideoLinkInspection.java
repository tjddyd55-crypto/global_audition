package com.audition.platform.application.media;

public record VideoLinkInspection(
        VideoProvider provider,
        String normalizedUrl,
        String providerVideoId,
        boolean supported
) {
    public static VideoLinkInspection unsupported() {
        return new VideoLinkInspection(VideoProvider.UNKNOWN, null, null, false);
    }
}
