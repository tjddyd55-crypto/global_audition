package com.audition.platform.application.media;

import com.audition.platform.domain.util.BilibiliVideo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VideoLinkValidation {

    private final VideoProviderPolicy policy;

    public VideoLinkValidation(VideoProviderPolicy policy) {
        this.policy = policy;
    }

    public String audition(String raw) {
        rejectBilibiliIfDisabled(raw, true);
        return VideoLinks.audition(raw);
    }

    public String embeddable(String raw) {
        rejectBilibiliIfDisabled(raw, false);
        return VideoLinks.embeddable(raw);
    }

    public String resolveBilibili(String raw) {
        if (!policy.bilibiliEnabled()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "VIDEO_PROVIDER_DISABLED");
        }
        return VideoLinks.bilibili(raw);
    }

    public boolean bilibiliPlaybackAllowed(String url) {
        if (url == null || url.isBlank()) {
            return true;
        }
        if (BilibiliVideo.input(url.trim()) == null) {
            return true;
        }
        return policy.bilibiliEnabled();
    }

    private void rejectBilibiliIfDisabled(String raw, boolean allowSocial) {
        if (raw == null || raw.isBlank() || policy.bilibiliEnabled()) {
            return;
        }
        String input = raw.trim();
        if (BilibiliVideo.input(input) != null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "VIDEO_PROVIDER_DISABLED");
        }
        if (!allowSocial && input.contains("bilibili")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "VIDEO_PROVIDER_DISABLED");
        }
    }
}