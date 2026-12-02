package com.audition.platform.application.i18n.translation;

import java.util.Collection;
import java.util.Map;

/** Google NMT 과금 문자 추정(코드포인트 합). 호출 전 할당량 예약에 쓴다. */
public final class TranslationCharacterEstimator {

    private TranslationCharacterEstimator() {
    }

    public static int fromSource(TranslationSource source) {
        int total = codePoints(source.title())
                + codePoints(source.description())
                + codePoints(source.location())
                + codePoints(source.agencyName());
        total += fromStrings(source.recruitFields());
        total += fromStrings(source.qualifications());
        total += fromStrings(source.schedules());
        total += fromStrings(source.benefits());
        return total;
    }

    public static int fromFields(Map<String, String> fields) {
        if (fields == null || fields.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (String value : fields.values()) {
            total += codePoints(value);
        }
        return total;
    }

    private static int fromStrings(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (String value : values) {
            total += codePoints(value);
        }
        return total;
    }

    private static int codePoints(String raw) {
        if (raw == null || raw.isEmpty()) {
            return 0;
        }
        return raw.codePointCount(0, raw.length());
    }
}