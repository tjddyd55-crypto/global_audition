package com.audition.platform.application.media;

import com.audition.platform.domain.util.BilibiliVideo;
import com.audition.platform.domain.util.SocialVideoUrls;
import com.audition.platform.domain.util.YoutubeUrls;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 사용자 입력 URL을 공급자·정규 URL로만 해석한다. 네트워크 호출은 하지 않는다.
 */
@Component
public class VideoLinkInspector {

    private static final Pattern VIMEO_ID = Pattern.compile("^/(?:video/)?([0-9]{6,12})(?:/.*)?$");
    private static final Pattern TIKTOK_ID = Pattern.compile("/(?:video|photo)/([0-9]{5,32})");
    private static final Pattern INSTAGRAM_ID = Pattern.compile("/(?:reel|reels|p|tv)/([A-Za-z0-9_-]{5,64})");

    private final String r2PublicHost;
    private final String publicBaseHost;

    public VideoLinkInspector(
            @Value("${app.r2.public-url:}") String r2PublicUrl,
            @Value("${app.public-base-url:}") String publicBaseUrl) {
        this.r2PublicHost = hostOf(r2PublicUrl);
        this.publicBaseHost = hostOf(publicBaseUrl);
    }

    public VideoLinkInspection inspect(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > 2048) {
            return VideoLinkInspection.unsupported();
        }
        String input = raw.trim();
        VideoLinkInspection youtube = youtube(input);
        if (youtube != null) return youtube;
        URI uri = httpsUri(input);
        if (uri == null) return VideoLinkInspection.unsupported();
        String host = stripWww(uri.getHost());
        VideoLinkInspection matched = matchHost(uri, host);
        return matched != null ? matched : VideoLinkInspection.unsupported();
    }

    private VideoLinkInspection matchHost(URI uri, String host) {
        if (isVimeo(host)) return vimeo(uri);
        if (isTikTok(host)) return tiktok(uri, host);
        if ("instagram.com".equals(host)) return instagram(uri);
        if (BilibiliVideo.parse(uri) != null || BilibiliVideo.isShort(uri)) return bilibili(uri);
        if (isR2(uri, host)) return r2(uri);
        return null;
    }

    private static VideoLinkInspection youtube(String input) {
        String id = YoutubeUrls.tryExtractYoutubeVideoId(input);
        if (id == null) return null;
        return new VideoLinkInspection(
                VideoProvider.YOUTUBE,
                "https://www.youtube.com/watch?v=" + id,
                id,
                true);
    }

    private static VideoLinkInspection vimeo(URI uri) {
        Matcher matcher = VIMEO_ID.matcher(uri.getPath() == null ? "" : uri.getPath());
        if (!matcher.matches()) return VideoLinkInspection.unsupported();
        String id = matcher.group(1);
        return new VideoLinkInspection(VideoProvider.VIMEO, "https://vimeo.com/" + id, id, true);
    }

    private static VideoLinkInspection tiktok(URI uri, String host) {
        String path = uri.getPath() == null ? "" : uri.getPath();
        Matcher matcher = TIKTOK_ID.matcher(path);
        String id = matcher.find() ? matcher.group(1) : null;
        if (id == null && path.replace("/", "").isBlank()) return VideoLinkInspection.unsupported();
        String normalized = id == null ? uri.toString() : "https://www.tiktok.com/@_/video/" + id;
        if (id == null && (host.equals("vm.tiktok.com") || host.equals("vt.tiktok.com"))) {
            normalized = "https://" + host + path;
        }
        return new VideoLinkInspection(VideoProvider.TIKTOK, normalized, id, true);
    }

    private static VideoLinkInspection instagram(URI uri) {
        String path = uri.getPath() == null ? "" : uri.getPath();
        Matcher matcher = INSTAGRAM_ID.matcher(path);
        if (!matcher.find()) return VideoLinkInspection.unsupported();
        String id = matcher.group(1);
        String kind = path.contains("/p/") ? "p" : path.contains("/tv/") ? "tv" : "reel";
        return new VideoLinkInspection(
                VideoProvider.INSTAGRAM,
                "https://www.instagram.com/" + kind + "/" + id + "/",
                id,
                true);
    }

    private static VideoLinkInspection bilibili(URI uri) {
        BilibiliVideo video = BilibiliVideo.parse(uri);
        if (video != null) {
            return new VideoLinkInspection(VideoProvider.BILIBILI, video.url(), video.id(), true);
        }
        return new VideoLinkInspection(VideoProvider.BILIBILI, uri.toString(), null, true);
    }

    private VideoLinkInspection r2(URI uri) {
        return new VideoLinkInspection(VideoProvider.R2, uri.toString(), null, true);
    }

    private boolean isR2(URI uri, String host) {
        if (r2PublicHost != null && r2PublicHost.equals(host)) return true;
        if (host.endsWith(".r2.dev")) return true;
        String path = uri.getPath() == null ? "" : uri.getPath();
        return publicBaseHost != null && publicBaseHost.equals(host) && path.startsWith("/api/public/r2/");
    }

    static URI httpsUri(String raw) {
        String value = raw.matches("(?i)^https?://.*") ? raw : "https://" + raw;
        try {
            URI uri = URI.create(value);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return null;
            if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getPort() != -1) return null;
            return uri;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    static String stripWww(String host) {
        if (host == null) return "";
        String lower = host.toLowerCase(Locale.ROOT);
        return lower.startsWith("www.") ? lower.substring(4) : lower;
    }

    private static boolean isVimeo(String host) {
        return "vimeo.com".equals(host) || "player.vimeo.com".equals(host);
    }

    private static boolean isTikTok(String host) {
        return "tiktok.com".equals(host) || "vm.tiktok.com".equals(host)
                || "vt.tiktok.com".equals(host) || host.endsWith(".tiktok.com");
    }

    private static String hostOf(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            URI uri = URI.create(url.trim());
            return uri.getHost() == null ? null : uri.getHost().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public boolean looksLikeAuditionLink(String raw) {
        VideoLinkInspection inspection = inspect(raw);
        if (inspection.supported()) return true;
        return SocialVideoUrls.isValidAuditionVideoUrl(raw);
    }
}
