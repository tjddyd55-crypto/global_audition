package com.audition.platform.application.i18n;

import com.audition.platform.application.i18n.content.ContentTranslationLimitException;
import com.audition.platform.application.i18n.content.ContentTranslationQuota;
import com.audition.platform.application.i18n.content.ContentTranslationRows.NewJob;
import com.audition.platform.application.i18n.content.ContentTypes;
import com.audition.platform.application.i18n.content.MemoryContentTranslationStore;
import com.audition.platform.application.i18n.content.TranslationCostEstimator;
import com.audition.platform.application.i18n.content.EffectiveTranslationQueueLimits;
import com.audition.platform.application.i18n.content.TestTranslationQueueLimits;
import com.audition.platform.application.i18n.content.TranslationQueueProperties;
import com.audition.platform.application.i18n.translation.ProviderUsage;
import com.audition.platform.application.i18n.translation.TranslationDocumentDraft;
import com.audition.platform.application.i18n.translation.TranslationProvider;
import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionRepository;
import com.audition.platform.domain.audition.AuditionTranslationAttempt;
import com.audition.platform.domain.audition.AuditionTranslationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditionAutoTranslationQuotaTest {

    private final MemoryContentTranslationStore store = new MemoryContentTranslationStore();
    private TranslationQueueProperties properties;
    private ContentTranslationQuota quota;
    private EffectiveTranslationQueueLimits queueLimits;
    private AuditionAutoTranslationService service;
    private Audition audition;
    private TranslationProvider provider;

    @BeforeEach
    void setUp() {
        properties = new TranslationQueueProperties();
        properties.setUserJobsPerHour(100);
        properties.setAuditionForceJobsPerHour(1);
        queueLimits = TestTranslationQueueLimits.mirror(properties);
        quota = new ContentTranslationQuota(store, queueLimits);
        AuditionRepository auditionRepository = mock(AuditionRepository.class);
        AuditionTranslationRepository translationRepository = mock(AuditionTranslationRepository.class);
        provider = mock(TranslationProvider.class);
        TranslationAttemptRecorder attemptRecorder = mock(TranslationAttemptRecorder.class);
        when(provider.providerId()).thenReturn("MOCK");
        when(provider.isConfigured()).thenReturn(true);
        when(attemptRecorder.start(any(), any(), any())).thenReturn(UUID.randomUUID());
        when(attemptRecorder.startContent(any())).thenAnswer(invocation -> store.insertAttempt(invocation.getArgument(0)));
        when(attemptRecorder.finish(any(), any(), any(), any())).thenReturn(new AuditionTranslationAttempt());
        when(translationRepository.findById(any())).thenReturn(Optional.empty());
        when(translationRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = new AuditionAutoTranslationService(
                auditionRepository, translationRepository, provider, attemptRecorder, quota, store,
                new TranslationCostEstimator(properties), queueLimits);
        audition = new Audition();
        audition.setId(UUID.randomUUID());
        audition.setOwnerId(UUID.randomUUID());
        audition.setTitle("원문");
        audition.setDescription("설명");
        audition.setDefaultLocale("ko");
        when(auditionRepository.findById(audition.getId())).thenReturn(Optional.of(audition));
        when(provider.translateDocument(any(), any(), any())).thenAnswer(invocation ->
                new TranslationDocumentDraft(Map.copyOf(invocation.getArgument(1)), new ProviderUsage(null, null, null, 80)));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                audition.getOwnerId(), "n/a", List.of(new SimpleGrantedAuthority("ROLE_AGENCY"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void forceRepeatsAreRateLimited() {
        service.translateLocale(audition.getId(), "en", true);
        ContentTranslationLimitException ex = assertThrows(
                ContentTranslationLimitException.class,
                () -> service.translateLocale(audition.getId(), "en", true));
        assertEquals(ContentTypes.RATE_LIMITED, ex.getCode());
        verify(provider).translateDocument(any(), any(), any());
    }

    @Test
    void userHourlyQuotaBlocksBeforeProvider() {
        properties.setUserJobsPerHour(1);
        queueLimits = TestTranslationQueueLimits.mirror(properties);
        quota = new ContentTranslationQuota(store, queueLimits);
        store.recordIntakeJob(new NewJob(UUID.randomUUID(), ContentTypes.AUDITION_POSTING, audition.getId(), "en",
                "h", audition.getOwnerId(), audition.getOwnerId(), 1, false));

        AuditionRepository repo = mock(AuditionRepository.class);
        when(repo.findById(audition.getId())).thenReturn(Optional.of(audition));
        AuditionTranslationRepository translationRepository = mock(AuditionTranslationRepository.class);
        when(translationRepository.findById(any())).thenReturn(Optional.empty());
        TranslationAttemptRecorder attemptRecorder = mock(TranslationAttemptRecorder.class);
        when(attemptRecorder.start(any(), any(), any())).thenReturn(UUID.randomUUID());
        service = new AuditionAutoTranslationService(
                repo, translationRepository, provider, attemptRecorder, quota, store,
                new TranslationCostEstimator(properties), queueLimits);

        assertThrows(ContentTranslationLimitException.class, () -> service.translateLocale(audition.getId(), "mn", false));
        verify(provider, never()).translateDocument(any(), any(), any());
    }
}