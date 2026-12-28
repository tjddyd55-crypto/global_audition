package com.audition.platform.application.media;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class VideoMetadataServiceTest {

    @Test
    void unsupportedLinksNeverSucceed() {
        VideoMetadataService service = new VideoMetadataService(
                true,
                new VideoLinkInspector("https://pub-test-placeholder.r2.dev", "http://localhost:8080"),
                mock(SafePublicHttpClient.class));
        VideoMetadataSnapshot snapshot = service.validate("https://127.0.0.1/secret");
        assertEquals(VideoValidationStatus.UNSUPPORTED, snapshot.status());
        assertEquals("UNSUPPORTED_HOST", snapshot.reason());
    }

    @Test
    void disabledCheckStaysUnverified() {
        VideoMetadataService service = new VideoMetadataService(
                false,
                new VideoLinkInspector("https://pub-test-placeholder.r2.dev", "http://localhost:8080"),
                mock(SafePublicHttpClient.class));
        VideoMetadataSnapshot snapshot = service.validate("https://youtu.be/dQw4w9WgXcQ");
        assertEquals(VideoValidationStatus.UNVERIFIED, snapshot.status());
        assertEquals("CHECK_DISABLED", snapshot.reason());
        assertEquals(VideoProvider.YOUTUBE, snapshot.provider());
    }
}
