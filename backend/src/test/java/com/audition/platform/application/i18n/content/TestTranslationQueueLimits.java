package com.audition.platform.application.i18n.content;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 단위 테스트용: DB 정책을 TranslationQueueProperties 와 동일 값으로 미러링. */
public final class TestTranslationQueueLimits {

    private TestTranslationQueueLimits() {
    }

    public static EffectiveTranslationQueueLimits mirror(TranslationQueueProperties properties) {
        JdbcTranslationQuotaPolicyStore policies = mock(JdbcTranslationQuotaPolicyStore.class);
        when(policies.require()).thenReturn(new TranslationQuotaPolicyRow(
                properties.isEnabled(),
                properties.getGlobalDailyBilledCharacters(),
                properties.getGlobalMonthlyBilledCharacters(),
                properties.getUserDailyBilledCharacters(),
                properties.getUserMonthlyBilledCharacters(),
                properties.getAgencyDailyBilledCharacters(),
                properties.getAgencyMonthlyBilledCharacters(),
                properties.getAuditionForceCooldownSeconds(),
                properties.getAuditionForceMaxPerDay(),
                properties.getAgencyForceMaxPerDay(),
                Instant.EPOCH,
                UUID.randomUUID()));
        return new EffectiveTranslationQueueLimits(properties, policies);
    }
}