package com.audition.platform.application.i18n;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * UI·콘텐츠가 공유하는 BCP-47 short locale.
 * 1급: ko / en / mn / km(크메르어) / uz(우즈베크어, 라틴). 기존 next-intl 로케일도 유지.
 * 언어 코드(km, uz)는 국가 코드(KH, UZ)와 별개다.
 */
public final class ContentLocales {

    public static final String DEFAULT = "ko";
    public static final String FALLBACK = "en";
    public static final Set<String> SUPPORTED = Set.of(
            "ko", "en", "mn", "km", "uz", "zh-CN", "zh-TW", "ja", "zh", "es", "fr", "de");
    public static final Set<String> PRIMARY = Set.of("ko", "en", "mn", "km", "uz", "zh-CN", "zh-TW", "ja");
    public static final int AUTHORING_MAX_LENGTH = 16;

    private ContentLocales() {
    }

    /**
     * 오디션 작성 언어. 공통 번역 테이블(VARCHAR 35)과 달리 이 경로는 16자까지다.
     * 케이스만 정규화하고, 저장된 default_locale 값을 영어로 바꾸지는 않는다.
     * 비어 있거나 형식이 아니면 빈 문자열.
     */
    public static String canonicalTag(String raw) {
        String tag = Bcp47Tags.canonicalize(raw);
        if (tag.isEmpty() || tag.length() > AUTHORING_MAX_LENGTH) {
            return "";
        }
        return tag;
    }

    public static String requireAuthoringLocale(String raw) {
        String tag = canonicalTag(raw);
        if (tag.isEmpty()) {
            throw new IllegalArgumentException("invalid authoring locale");
        }
        return tag;
    }

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT;
        }
        String tag = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        if (tag.startsWith("zh-")) {
            return tag.matches("zh-(tw|hk|mo|hant)(-.*)?") ? "zh-TW" : "zh-CN";
        }
        int dash = tag.indexOf('-');
        String language = dash > 0 ? tag.substring(0, dash) : tag;
        if (SUPPORTED.contains(language)) {
            return language;
        }
        return FALLBACK;
    }

    /**
     * 오디션 동기 일괄 번역 대상: 서비스 1급 로케일(PRIMARY)에서 원문 제외(최대 7개).
     * zh/zh-CN 중복 없음 — PRIMARY는 zh-CN·zh-TW만 포함한다.
     */
    public static List<String> autoTranslationTargets(String sourceLocale) {
        String source = normalize(sourceLocale == null ? DEFAULT : sourceLocale);
        List<String> ordered = new ArrayList<>(PRIMARY);
        ordered.sort(String::compareTo);
        return ordered.stream().filter(locale -> !locale.equals(source)).toList();
    }

    public static boolean isSupported(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        String tag = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        int dash = tag.indexOf('-');
        String language = dash > 0 ? tag.substring(0, dash) : tag;
        return SUPPORTED.contains(language);
    }
}
