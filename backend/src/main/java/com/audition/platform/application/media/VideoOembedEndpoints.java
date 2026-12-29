package com.audition.platform.application.media;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;

final class VideoOembedEndpoints {

    static final Set<String> FETCH_HOSTS = Set.of(
            "www.youtube.com", "youtube.com", "youtu.be", "m.youtube.com",
            "vimeo.com", "player.vimeo.com",
            "www.tiktok.com", "tiktok.com", "vm.tiktok.com", "vt.tiktok.com", "*.tiktok.com",
            "www.instagram.com", "instagram.com",
            "www.bilibili.com", "bilibili.com", "m.bilibili.com", "b23.tv",
            "*.r2.dev");

    private VideoOembedEndpoints() {}

    static String oembedUrl(VideoLinkInspection inspection) {
        String encoded = URLEncoder.encode(inspection.normalizedUrl(), StandardCharsets.UTF_8);
        return switch (inspection.provider()) {
            case YOUTUBE -> "https://www.youtube.com/oembed?format=json&url=" + encoded;
            case VIMEO -> "https://vimeo.com/api/oembed.json?url=" + encoded;
            case TIKTOK -> "https://www.tiktok.com/oembed?url=" + encoded;
            default -> null;
        };
    }
}
