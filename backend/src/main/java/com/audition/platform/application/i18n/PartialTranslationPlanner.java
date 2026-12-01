package com.audition.platform.application.i18n;

import com.audition.platform.application.i18n.translation.TranslationSource;
import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionTranslation;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 변경된 논리 필드만 공급자에 보내고, 저장된 번역은 나머지 필드를 유지한다.
 * force 또는 기준 필드 해시가 없으면 전체 필드를 보낸다.
 */
public final class PartialTranslationPlanner {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private PartialTranslationPlanner() {
    }

    public record Plan(Map<String, String> requestFields, boolean partial) {

        public static Plan full(Map<String, String> fields) {
            return new Plan(fields, false);
        }

        public static Plan partial(Map<String, String> fields) {
            return new Plan(fields, true);
        }
    }

    public static Plan planAudition(boolean force, Audition audition, AuditionTranslation existing) {
        TranslationSource source = TranslationSource.fromAudition(audition);
        Map<String, String> full = AuditionTranslationFieldMaps.toFieldMap(source);
        if (force || existing == null || !present(existing.getSourceFieldHashes())) {
            return Plan.full(full);
        }
        Set<TranslationLogicalField> changed = TranslationLogicalField.changedFromStored(
                existing.getSourceFieldHashes(), SourceFieldHashes.ofAudition(audition));
        if (changed.isEmpty()) {
            return Plan.partial(Map.of());
        }
        Map<String, String> request = selectAuditionSourceFields(full, changed);
        return Plan.partial(request);
    }

    public static Map<String, String> mergeAuditionTranslation(AuditionTranslation existing, Map<String, String> partial) {
        Map<String, String> merged = translatedFieldMap(existing);
        if (partial != null) {
            partial.forEach(merged::put);
        }
        return merged;
    }

    public static Plan planContent(boolean force, Map<String, String> sourceFields, String storedFieldHashes) {
        if (force || !present(storedFieldHashes)) {
            return Plan.full(copy(sourceFields));
        }
        String current = SourceFieldHashes.ofContentFields(sourceFields);
        Set<TranslationLogicalField> changed = TranslationLogicalField.changedFromStored(storedFieldHashes, current);
        if (changed.isEmpty()) {
            return Plan.partial(Map.of());
        }
        return Plan.partial(selectContentSourceFields(sourceFields, changed));
    }

    public static Map<String, String> parseStoredContentFields(String bodyJson) {
        if (!present(bodyJson)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, String> map = MAPPER.readValue(bodyJson, new TypeReference<>() {});
            return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
        } catch (Exception ex) {
            return new LinkedHashMap<>();
        }
    }

    public static Map<String, String> mergeContentFields(Map<String, String> existingTranslated, Map<String, String> partial) {
        Map<String, String> merged = new LinkedHashMap<>();
        if (existingTranslated != null) {
            merged.putAll(existingTranslated);
        }
        if (partial != null) {
            partial.forEach(merged::put);
        }
        return merged;
    }

    private static Map<String, String> selectAuditionSourceFields(
            Map<String, String> full, Set<TranslationLogicalField> changed) {
        Map<String, String> request = new LinkedHashMap<>();
        if (changed.contains(TranslationLogicalField.TITLE)) {
            request.put("title", full.getOrDefault("title", ""));
        }
        if (changed.contains(TranslationLogicalField.DESCRIPTION)) {
            request.put("description", full.getOrDefault("description", ""));
        }
        if (changed.contains(TranslationLogicalField.BODY)) {
            request.put("recruitFields", full.getOrDefault("recruitFields", ""));
            request.put("qualifications", full.getOrDefault("qualifications", ""));
            request.put("schedules", full.getOrDefault("schedules", ""));
            request.put("benefits", full.getOrDefault("benefits", ""));
        }
        return request;
    }

    private static Map<String, String> selectContentSourceFields(
            Map<String, String> fields, Set<TranslationLogicalField> changed) {
        Map<String, String> request = new LinkedHashMap<>();
        Map<String, String> source = copy(fields);
        boolean hasDescriptionKey = source.containsKey("description");
        String descriptionKey = hasDescriptionKey ? "description" : "introText";
        for (Map.Entry<String, String> entry : source.entrySet()) {
            String key = entry.getKey();
            TranslationLogicalField logical = logicalContentKey(key, descriptionKey);
            if (changed.contains(logical)) {
                request.put(key, entry.getValue());
            }
        }
        return request;
    }

    private static TranslationLogicalField logicalContentKey(String key, String descriptionKey) {
        if ("title".equals(key)) {
            return TranslationLogicalField.TITLE;
        }
        if (descriptionKey.equals(key)) {
            return TranslationLogicalField.DESCRIPTION;
        }
        return TranslationLogicalField.BODY;
    }

    private static Map<String, String> translatedFieldMap(AuditionTranslation row) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("title", text(row.getTitle()));
        fields.put("description", text(row.getDescription()));
        fields.put("location", text(row.getLocation()));
        fields.put("agencyName", text(row.getAgencyName()));
        fields.put("recruitFields", joinLines(row.getRecruitFields()));
        fields.put("qualifications", joinLines(row.getQualifications()));
        fields.put("schedules", joinLines(row.getSchedules()));
        fields.put("benefits", joinLines(row.getBenefits()));
        return fields;
    }

    private static String joinLines(String[] values) {
        if (values == null || values.length == 0) {
            return "";
        }
        return String.join("\n", values);
    }

    private static Map<String, String> copy(Map<String, String> fields) {
        return fields == null ? new LinkedHashMap<>() : new LinkedHashMap<>(fields);
    }

    private static String text(String raw) {
        return raw == null ? "" : raw;
    }

    private static boolean present(String raw) {
        return raw != null && !raw.isBlank();
    }
}