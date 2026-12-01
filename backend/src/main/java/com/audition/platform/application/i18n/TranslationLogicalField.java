package com.audition.platform.application.i18n;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.EnumSet;
import java.util.Set;

/** 제목·설명·본문 단위 변경 감지. location·agencyName 은 필드 해시 대상이 아니다. */
public enum TranslationLogicalField {
    TITLE,
    DESCRIPTION,
    BODY;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static Set<TranslationLogicalField> changedFromStored(String storedFields, String currentFields) {
        if (!present(storedFields) || !present(currentFields)) {
            return EnumSet.allOf(TranslationLogicalField.class);
        }
        try {
            JsonNode stored = MAPPER.readTree(storedFields);
            JsonNode current = MAPPER.readTree(currentFields);
            EnumSet<TranslationLogicalField> changed = EnumSet.noneOf(TranslationLogicalField.class);
            if (!textHash(stored, "title").equals(textHash(current, "title"))) {
                changed.add(TITLE);
            }
            if (!textHash(stored, "description").equals(textHash(current, "description"))) {
                changed.add(DESCRIPTION);
            }
            if (!textHash(stored, "body").equals(textHash(current, "body"))) {
                changed.add(BODY);
            }
            return changed.isEmpty() ? EnumSet.noneOf(TranslationLogicalField.class) : changed;
        } catch (Exception ex) {
            return EnumSet.allOf(TranslationLogicalField.class);
        }
    }

    private static String textHash(JsonNode node, String key) {
        if (node == null || !node.has(key)) {
            return "";
        }
        JsonNode value = node.get(key);
        return value == null || value.isNull() ? "" : value.asText("");
    }

    private static boolean present(String raw) {
        return raw != null && !raw.isBlank();
    }
}