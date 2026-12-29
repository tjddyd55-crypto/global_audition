package com.audition.platform.application.media;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OembedMetadataParserTest {

    @Test
    void readsTitleThumbnailAndDuration() {
        var parsed = OembedMetadataParser.parse("""
                {"title":"Demo","thumbnail_url":"https://i.ytimg.com/vi/abc/hqdefault.jpg","duration":95}
                """);
        assertEquals("Demo", parsed.title());
        assertEquals("https://i.ytimg.com/vi/abc/hqdefault.jpg", parsed.thumbnailUrl());
        assertEquals(95, parsed.durationSeconds());
    }

    @Test
    void ignoresNonHttpsThumbnails() {
        var parsed = OembedMetadataParser.parse("{\"thumbnail_url\":\"http://example.com/a.jpg\"}");
        assertNull(parsed.thumbnailUrl());
    }
}
