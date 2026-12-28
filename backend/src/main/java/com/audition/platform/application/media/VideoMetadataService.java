package com.audition.platform.application.media;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.util.Set;

/**
 * 공개 도달 가능성과 oEmbed 메타데이터를 확인한다.
 * 실패는 구조화된 사유로 반환하며 성공으로 위장하지 않는다.
 */
@Service
public class VideoMetadataService {

    private static final Logger log = LoggerFactory.getLogger(VideoMetadataService.class);

    private final boolean enabled;
    private final VideoLinkInspector inspector;
    private final SafePublicHttpClient http;

    public VideoMetadataService(
            @Value("${app.video.metadata-check.enabled:true}") boolean enabled,
            VideoLinkInspector inspector,
            SafePublicHttpClient http) {
        this.enabled = enabled;
        this.inspector = inspector;
        this.http = http;
    }

    public VideoMetadataSnapshot validate(String raw) {
        VideoLinkInspection inspection = inspector.inspect(raw);
        Instant now = Instant.now();
        if (!inspection.supported()) {
            return snapshot(VideoValidationStatus.UNSUPPORTED, "UNSUPPORTED_HOST", inspection, null, now);
        }
        if (!enabled) {
            return snapshot(VideoValidationStatus.UNVERIFIED, "CHECK_DISABLED", inspection, null, now);
        }
        try {
            return fetch(inspection, now);
        } catch (Exception ex) {
            log.debug("video metadata check failed: {}", ex.getClass().getSimpleName());
            return snapshot(VideoValidationStatus.UNVERIFIED, "CHECK_FAILED", inspection, null, now);
        }
    }

    private VideoMetadataSnapshot fetch(VideoLinkInspection inspection, Instant now) throws Exception {
        String oembed = VideoOembedEndpoints.oembedUrl(inspection);
        if (oembed != null) {
            return fromOembed(inspection, oembed, now);
        }
        return fromPublicPage(inspection, now);
    }

    private VideoMetadataSnapshot fromOembed(VideoLinkInspection inspection, String oembed, Instant now)
            throws Exception {
        SafePublicHttpClient.Fetched fetched = http.get(URI.create(oembed), VideoOembedEndpoints.FETCH_HOSTS);
        VideoValidationStatus status = statusOf(fetched.status());
        if (status != VideoValidationStatus.VERIFIED) {
            return snapshot(status, reasonOf(fetched.status()), inspection, null, now);
        }
        OembedMetadataParser.Parsed parsed = OembedMetadataParser.parse(fetched.body());
        return new VideoMetadataSnapshot(
                VideoValidationStatus.VERIFIED, null, inspection.provider(), inspection.normalizedUrl(),
                parsed.thumbnailUrl(), parsed.title(), parsed.durationSeconds(), now);
    }

    private VideoMetadataSnapshot fromPublicPage(VideoLinkInspection inspection, Instant now) throws Exception {
        URI page = URI.create(inspection.normalizedUrl());
        Set<String> hosts = hostsFor(inspection, page);
        SafePublicHttpClient.Fetched fetched = http.get(page, hosts);
        VideoValidationStatus status = statusOf(fetched.status());
        if (inspection.provider() == VideoProvider.R2 && status == VideoValidationStatus.VERIFIED) {
            return snapshot(VideoValidationStatus.VERIFIED, null, inspection, null, now);
        }
        String reason = status == VideoValidationStatus.VERIFIED ? "METADATA_LIMITED" : reasonOf(fetched.status());
        VideoValidationStatus stored = status == VideoValidationStatus.VERIFIED
                ? VideoValidationStatus.UNVERIFIED : status;
        return snapshot(stored, reason, inspection, null, now);
    }

    private static Set<String> hostsFor(VideoLinkInspection inspection, URI page) {
        if (inspection.provider() == VideoProvider.R2 && page.getHost() != null) {
            return Set.of(page.getHost().toLowerCase());
        }
        return VideoOembedEndpoints.FETCH_HOSTS;
    }

    static VideoValidationStatus statusOf(int httpStatus) {
        if (httpStatus == 200) return VideoValidationStatus.VERIFIED;
        if (httpStatus == 401 || httpStatus == 403) return VideoValidationStatus.UNAVAILABLE;
        if (httpStatus == 400 || httpStatus == 404 || httpStatus == 410) return VideoValidationStatus.UNAVAILABLE;
        return VideoValidationStatus.UNVERIFIED;
    }

    static String reasonOf(int httpStatus) {
        if (httpStatus == 401 || httpStatus == 403) return "PRIVATE_OR_RESTRICTED";
        if (httpStatus == 400 || httpStatus == 404 || httpStatus == 410) return "DELETED_OR_MISSING";
        return "PROVIDER_ERROR";
    }

    private static VideoMetadataSnapshot snapshot(
            VideoValidationStatus status,
            String reason,
            VideoLinkInspection inspection,
            OembedMetadataParser.Parsed parsed,
            Instant now) {
        String thumb = parsed == null ? fallbackThumb(inspection) : parsed.thumbnailUrl();
        String title = parsed == null ? null : parsed.title();
        Integer duration = parsed == null ? null : parsed.durationSeconds();
        return new VideoMetadataSnapshot(
                status, reason, inspection.provider(), inspection.normalizedUrl(), thumb, title, duration, now);
    }

    private static String fallbackThumb(VideoLinkInspection inspection) {
        if (inspection.provider() == VideoProvider.YOUTUBE && inspection.providerVideoId() != null) {
            return "https://i.ytimg.com/vi/" + inspection.providerVideoId() + "/hqdefault.jpg";
        }
        return null;
    }
}
