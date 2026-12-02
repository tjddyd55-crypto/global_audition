package com.audition.platform.application.i18n.content;

import com.audition.platform.application.i18n.translation.ProviderUsage;
import com.audition.platform.application.i18n.content.ContentTranslationRows.AttemptFinish;
import com.audition.platform.application.i18n.content.ContentTranslationRows.NewAttempt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ContentTranslationQuotaCharacterTest {

    private MemoryContentTranslationStore store;
    private TranslationQueueProperties properties;
    private ContentTranslationQuota quota;
    private final UUID user = UUID.randomUUID();
    private final UUID agency = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        store = new MemoryContentTranslationStore();
        properties = new TranslationQueueProperties();
        properties.setGlobalDailyBilledCharacters(100);
        properties.setGlobalMonthlyBilledCharacters(1_000);
        quota = new ContentTranslationQuota(store, TestTranslationQueueLimits.mirror(properties));
    }

    @Test
    void reservationCountsTowardGlobalDailyCap() {
        UUID attemptId = store.insertAttempt(sampleAttempt());
        quota.reserveForProviderCall(attemptId, user, agency, 60);
        UUID second = store.insertAttempt(sampleAttempt());
        assertThrows(ContentTranslationLimitException.class,
                () -> quota.reserveForProviderCall(second, user, agency, 50));
        store.finishAttempt(new AttemptFinish(
                attemptId, ContentTypes.JOB_COMPLETED, null, null, new ProviderUsage(null, null, null, 40), 0L));
        assertDoesNotThrow(() -> quota.reserveForProviderCall(second, user, agency, 50));
    }

    private NewAttempt sampleAttempt() {
        return new NewAttempt(
                UUID.randomUUID(), ContentTypes.AUDITION_POSTING, UUID.randomUUID(), "en",
                UUID.randomUUID(), user, agency, "MOCK");
    }
}