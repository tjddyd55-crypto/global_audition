package com.audition.platform.application.media;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

final class OembedMetadataParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private OembedMetadataParser() {}

    record Parsed(String title, String thumbnailUrl, Integer durationSeconds) {}

    static Parsed parse(String json) {
        if (json == null || json.isBlank()) return new Parsed(null, null, null);
        try {
            JsonNode root = MAPPER.readTree(json);
            return new Parsed(text(root, "title"), httpsUrl(text(root, "thumbnail_url")), duration(root));
        } catch (Exception ex) {
            return new Parsed(null, null, null);
        }
    }

    private static String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || !node.isTextual()) return null;
        String value = node.asText().trim();
        if (value.isEmpty()) return null;
        return value.length() > 200 ? value.substring(0, 200) : value;
    }

    private static String httpsUrl(String value) {
        if (value == null) return null;
        return value.startsWith("https://") ? value : null;
    }

    private static Integer duration(JsonNode root) {
        JsonNode node = root.get("duration");
        if (node == null || !node.isNumber()) return null;
        int seconds = node.asInt();
        return seconds >= 0 ? seconds : null;
    }
}
