package com.audition.platform.application.i18n;

import com.audition.platform.application.i18n.translation.TranslationDraft;
import com.audition.platform.application.i18n.translation.TranslationSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class AuditionTranslationFieldMaps {

    private AuditionTranslationFieldMaps() {
    }

    static Map<String, String> toFieldMap(TranslationSource source) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("title", source.title());
        fields.put("description", source.description());
        fields.put("location", source.location());
        fields.put("agencyName", source.agencyName());
        fields.put("recruitFields", joinLines(source.recruitFields()));
        fields.put("qualifications", joinLines(source.qualifications()));
        fields.put("schedules", joinLines(source.schedules()));
        fields.put("benefits", joinLines(source.benefits()));
        return fields;
    }

    static TranslationDraft toDraft(Map<String, String> fields, TranslationSource source) {
        return new TranslationDraft(
                text(fields.get("title")),
                text(fields.get("description")),
                text(fields.get("location")),
                text(fields.get("agencyName")),
                readList(fields.get("recruitFields"), size(source.recruitFields())),
                readList(fields.get("qualifications"), size(source.qualifications())),
                readList(fields.get("schedules"), size(source.schedules())),
                readList(fields.get("benefits"), size(source.benefits())));
    }

    private static String joinLines(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join("\n", values);
    }

    private static List<String> readList(String raw, int expectedSize) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        String[] parts = raw.split("\n", -1);
        List<String> out = new ArrayList<>(parts.length);
        for (String part : parts) {
            out.add(part == null ? "" : part);
        }
        if (expectedSize > 0 && out.size() != expectedSize) {
            return out;
        }
        return out;
    }

    private static int size(List<String> values) {
        return values == null ? 0 : values.size();
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}