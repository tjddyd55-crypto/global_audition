package com.audition.platform.application.media;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VideoLinkInspectorTest {

    private final VideoLinkInspector inspector = new VideoLinkInspector(
            "https://pub-test-placeholder.r2.dev",
            "https://frontend-develop-3d3e.up.railway.app");

    @Test
    void normalizesYoutubeWatchAndShorts() {
        VideoLinkInspection watch = inspector.inspect("https://youtu.be/dQw4w9WgXcQ");
        assertEquals(VideoProvider.YOUTUBE, watch.provider());
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", watch.normalizedUrl());
        assertTrue(watch.supported());
    }

    @Test
    void acceptsVimeoTiktokInstagramAndR2() {
        assertEquals(VideoProvider.VIMEO, inspector.inspect("https://vimeo.com/123456789").provider());
        assertEquals(VideoProvider.TIKTOK, inspector.inspect("https://www.tiktok.com/@a/video/12345678901").provider());
        assertEquals(VideoProvider.INSTAGRAM, inspector.inspect("https://www.instagram.com/reel/AbCdEfGhIjK/").provider());
        assertEquals(VideoProvider.R2, inspector.inspect("https://pub-test-placeholder.r2.dev/clip.mp4").provider());
    }

    @Test
    void rejectsPrivateAndUnsupportedHosts() {
        assertFalse(inspector.inspect("https://127.0.0.1/video").supported());
        assertFalse(inspector.inspect("https://example.com/watch?v=dQw4w9WgXcQ").supported());
        assertEquals(VideoProvider.YOUTUBE, inspector.inspect("http://youtube.com/watch?v=dQw4w9WgXcQ").provider());
    }
}
