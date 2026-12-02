package com.audition.platform.application.i18n;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ContentLocalesAutoTranslationTest {

    @Test
    void primaryTargetsExcludeSourceAndDuplicates() {
        List<String> targets = ContentLocales.autoTranslationTargets("ko");
        assertEquals(7, targets.size());
        assertFalse(targets.contains("ko"));
        assertFalse(targets.contains("zh"));
        assertEquals(List.of("en", "ja", "km", "mn", "uz", "zh-CN", "zh-TW"), targets);
    }
}