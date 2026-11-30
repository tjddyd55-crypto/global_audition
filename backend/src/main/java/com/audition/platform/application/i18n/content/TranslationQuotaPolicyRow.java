package com.audition.platform.application.i18n.content;

import java.time.Instant;
import java.util.UUID;

public record TranslationQuotaPolicyRow(
        boolean autoTranslationEnabled,
        long globalDailyBilledCharacters,
        long globalMonthlyBilledCharacters,
        long userDailyBilledCharacters,
        long userMonthlyBilledCharacters,
        long agencyDailyBilledCharacters,
        long agencyMonthlyBilledCharacters,
        int auditionForceCooldownSeconds,
        int auditionForceMaxPerDay,
        int agencyForceMaxPerDay,
        Instant updatedAt,
        UUID updatedBy) {
}