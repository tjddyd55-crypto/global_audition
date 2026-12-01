package com.audition.platform.application.i18n;

import com.audition.platform.api.dto.AuditionTranslationView;
import com.audition.platform.application.i18n.content.ContentTranslationQuota;
import com.audition.platform.application.i18n.content.ContentTranslationRows.ContentSnapshot;
import com.audition.platform.application.i18n.content.ContentTranslationLimitException;
import com.audition.platform.application.i18n.content.ContentTranslationView;
import com.audition.platform.application.i18n.content.ContentTranslationWorker;
import com.audition.platform.application.i18n.content.ContentTypes;
import com.audition.platform.application.i18n.content.EffectiveTranslationQueueLimits;
import com.audition.platform.application.i18n.content.MemoryContentTranslationStore;
import com.audition.platform.application.i18n.content.TestTranslationQueueLimits;
import com.audition.platform.application.i18n.content.TranslationCostEstimator;
import com.audition.platform.application.i18n.content.TranslationQueueProperties;
import com.audition.platform.application.i18n.content.ContentTranslationService;
import com.audition.platform.application.i18n.LocaleRegistry;
import com.audition.platform.application.i18n.translation.ProviderUsage;
import com.audition.platform.application.i18n.translation.TranslationDocumentDraft;
import com.audition.platform.application.i18n.translation.TranslationDraft;
import com.audition.platform.application.i18n.translation.TranslationProvider;
import com.audition.platform.application.i18n.translation.TranslationProviderException;
import com.audition.platform.application.i18n.translation.TranslationSource;
import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionRepository;
import com.audition.platform.domain.audition.AuditionTranslation;
import com.audition.platform.domain.audition.AuditionTranslationAttempt;
import com.audition.platform.domain.audition.AuditionTranslationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PartialFieldTranslationTest {

    private AuditionRepository auditionRepository;
    private AuditionTranslationRepository translationRepository;
    private CountingProvider provider;
    private TranslationAttemptRecorder attemptRecorder;
    private ContentTranslationQuota quota;
    private MemoryContentTranslationStore store;
    private AuditionAutoTranslationService auditionService;
    private Audition audition;
    private final AtomicReference<AuditionTranslation> stored = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        auditionRepository = mock(AuditionRepository.class);
        translationRepository = mock(AuditionTranslationRepository.class);
        provider = new CountingProvider();
        attemptRecorder = mock(TranslationAttemptRecorder.class);
        store = new MemoryContentTranslationStore();
        TranslationQueueProperties properties = new TranslationQueueProperties();
        properties.setGlobalDailyBilledCharacters(80_000);
        properties.setGlobalMonthlyBilledCharacters(2_400_000);
        EffectiveTranslationQueueLimits queueLimits = TestTranslationQueueLimits.mirror(properties);
        quota = new ContentTranslationQuota(store, queueLimits);
        when(attemptRecorder.start(any(), any(), any())).thenReturn(UUID.randomUUID());
        when(attemptRecorder.finish(any(), any(), any(), any())).thenAnswer(invocation -> {
            AuditionTranslationAttempt attempt = new AuditionTranslationAttempt();
            attempt.setStatus(invocation.getArgument(1));
            attempt.setErrorCode(invocation.getArgument(2));
            attempt.setErrorMessage(invocation.getArgument(3));
            return attempt;
        });
        auditionService = new AuditionAutoTranslationService(
                auditionRepository, translationRepository, provider, attemptRecorder, quota, store,
                new TranslationCostEstimator(properties), queueLimits);
        audition = new Audition();
        audition.setId(UUID.randomUUID());
        audition.setOwnerId(UUID.randomUUID());
        audition.setTitle("원문 제목");
        audition.setDescription("원문 설명");
        audition.setDefaultLocale("ko");
        audition.setRecruitFields(new String[] {"보컬"});
        audition.setQualifications(new String[] {"만 14세 이상"});
        when(auditionRepository.findById(audition.getId())).thenReturn(Optional.of(audition));
        when(translationRepository.findById(any())).thenAnswer(invocation -> Optional.ofNullable(stored.get()));
        when(translationRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            stored.set(invocation.getArgument(0));
            return invocation.getArgument(0);
        });
        when(attemptRecorder.startContent(any())).thenAnswer(invocation -> store.insertAttempt(invocation.getArgument(0)));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                audition.getOwnerId(), null, List.of(new SimpleGrantedAuthority("ROLE_AGENCY"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void titleOnlyChangeRequestsTitleCharactersOnly() {
        AuditionTranslation existing = completed("en", "Old English");
        existing.setSourceFieldHashes(SourceFieldHashes.ofAudition(audition));
        existing.setRowVersion(1L);
        stored.set(existing);
        audition.setTitle("바뀐 제목");

        auditionService.translateLocale(audition.getId(), "en", false);

        assertEquals(1, provider.calls);
        assertEquals(Set.of("title"), provider.lastFields.keySet());
        assertEquals("바뀐 제목".codePointCount(0, "바뀐 제목".length()), provider.lastCharacters);
        assertEquals("en:바뀐 제목", stored.get().getTitle());
        assertEquals("Old translated description", stored.get().getDescription());
        assertEquals("en:만 14세 이상", stored.get().getQualifications()[0]);
    }

    @Test
    void manualProtectionBlocksWithoutProviderCall() {
        AuditionTranslation manual = completed("en", "Hand edited");
        manual.setManuallyEdited(true);
        manual.setOrigin(AuditionTranslation.ORIGIN_MANUAL);
        stored.set(manual);
        audition.setTitle("바뀐");

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class, () -> auditionService.translateLocale(audition.getId(), "en", false));
        assertEquals(409, ex.getStatusCode().value());
        assertEquals(0, provider.calls);
    }

    @Test
    void providerFailureKeepsExistingBody() {
        AuditionTranslation existing = completed("en", "Kept Title");
        existing.setDescription("Kept description");
        existing.setSourceFieldHashes(SourceFieldHashes.ofAudition(audition));
        existing.setRowVersion(2L);
        stored.set(existing);
        audition.setTitle("실패 유도");
        provider.failNext = true;

        AuditionTranslationView view = auditionService.translateLocale(audition.getId(), "en", false);

        assertEquals(AuditionTranslation.STATUS_FAILED, view.getAttemptStatus());
        assertEquals("Kept Title", stored.get().getTitle());
        assertEquals("Kept description", stored.get().getDescription());
    }

    @Test
    void quotaBlocksOversizedPartialRequestBeforeProvider() {
        TranslationQueueProperties properties = new TranslationQueueProperties();
        properties.setGlobalDailyBilledCharacters(3);
        EffectiveTranslationQueueLimits queueLimits = TestTranslationQueueLimits.mirror(properties);
        quota = new ContentTranslationQuota(store, queueLimits);
        auditionService = new AuditionAutoTranslationService(
                auditionRepository, translationRepository, provider, attemptRecorder, quota, store,
                new TranslationCostEstimator(properties), queueLimits);

        AuditionTranslation existing = completed("en", "Short");
        existing.setSourceFieldHashes(SourceFieldHashes.ofAudition(audition));
        stored.set(existing);
        audition.setTitle("12345");

        assertThrows(ContentTranslationLimitException.class,
                () -> auditionService.translateLocale(audition.getId(), "en", false));
        assertEquals(0, provider.calls);
    }

    @Test
    void contentWorkerKeepsUntouchedIntroText() throws Exception {
        TranslationQueueProperties properties = new TranslationQueueProperties();
        properties.setGlobalDailyBilledCharacters(80_000);
        EffectiveTranslationQueueLimits limits = TestTranslationQueueLimits.mirror(properties);
        CountingProvider contentProvider = new CountingProvider();
        MemoryContentTranslationStore contentStore = new MemoryContentTranslationStore();
        ContentTranslationQuota contentQuota = new ContentTranslationQuota(contentStore, limits);
        UUID contentId = UUID.randomUUID();
        UUID viewer = UUID.randomUUID();
        MutableSource source = new MutableSource();
        Map<String, String> initial = new LinkedHashMap<>();
        initial.put("title", "첫 제목");
        initial.put("introText", "첫 소개");
        initial.put("detailBody", "첫 상세");
        source.snapshot = new ContentSnapshot(ContentTypes.AUDITION_POSTING, contentId, "ko", initial, viewer, viewer);
        TranslationAttemptRecorder recorder = mock(TranslationAttemptRecorder.class);
        when(recorder.startContent(any())).thenAnswer(invocation -> contentStore.insertAttempt(invocation.getArgument(0)));
        doAnswer(invocation -> {
            contentStore.finishAttempt(invocation.getArgument(0));
            return null;
        }).when(recorder).finishContent(any());
        ContentTranslationService service = new ContentTranslationService(
                List.of(source), contentStore, contentQuota, new LocaleRegistry(), properties, new ObjectMapper());
        ContentTranslationWorker worker = new ContentTranslationWorker(
                contentStore, List.of(source), contentProvider, recorder,
                new TranslationCostEstimator(properties), properties, new ObjectMapper(), contentQuota);

        service.read(ContentTypes.AUDITION_POSTING, contentId, "en", false, viewer);
        worker.drain();
        String introBefore = contentStore.findTranslation(ContentTypes.AUDITION_POSTING, contentId, "en").orElseThrow().bodyJson();
        assertTrue(introBefore.contains("en:첫 소개"));

        Map<String, String> edited = new LinkedHashMap<>(initial);
        edited.put("title", "둘째 제목");
        source.snapshot = new ContentSnapshot(ContentTypes.AUDITION_POSTING, contentId, "ko", edited, viewer, viewer);
        service.read(ContentTypes.AUDITION_POSTING, contentId, "en", false, viewer);
        worker.drain();

        assertEquals(2, contentProvider.calls);
        assertEquals(Set.of("title"), contentProvider.lastFields.keySet());
        ContentTranslationView view = service.read(ContentTypes.AUDITION_POSTING, contentId, "en", false, viewer);
        assertEquals("en:둘째 제목", view.fields().get("title"));
        assertEquals("en:첫 소개", view.fields().get("introText"));
        assertEquals("en:첫 상세", view.fields().get("detailBody"));
    }

    @Test
    void logicalFieldDiffDetectsOnlyTitle() {
        Audition before = audition("A", "B");
        Audition after = audition("C", "B");
        Set<TranslationLogicalField> changed = TranslationLogicalField.changedFromStored(
                SourceFieldHashes.ofAudition(before), SourceFieldHashes.ofAudition(after));
        assertEquals(EnumSet.of(TranslationLogicalField.TITLE), changed);
    }

    private Audition audition(String title, String description) {
        Audition row = new Audition();
        row.setTitle(title);
        row.setDescription(description);
        row.setRecruitFields(new String[] {"R"});
        row.setQualifications(new String[] {"Q"});
        return row;
    }

    private AuditionTranslation completed(String locale, String title) {
        AuditionTranslation row = new AuditionTranslation();
        row.setAuditionId(audition.getId());
        row.setLocale(locale);
        row.setTitle(title);
        row.setDescription("Old translated description");
        row.setRecruitFields(new String[] {"en:보컬"});
        row.setQualifications(new String[] {"en:만 14세 이상"});
        row.setStatus(AuditionTranslation.STATUS_COMPLETED);
        row.setOrigin(AuditionTranslation.ORIGIN_AUTO);
        row.setProvider("MOCK");
        return row;
    }

    private static final class CountingProvider implements TranslationProvider {
        int calls;
        Map<String, String> lastFields = Map.of();
        int lastCharacters;
        boolean failNext;

        @Override
        public String providerId() {
            return "MOCK";
        }

        @Override
        public boolean isConfigured() {
            return true;
        }

        @Override
        public TranslationDraft translate(TranslationSource source, String targetLocale) {
            throw new UnsupportedOperationException();
        }

        @Override
        public TranslationDocumentDraft translateDocument(String sourceLocale, Map<String, String> fields, String targetLocale) {
            calls++;
            lastFields = Map.copyOf(fields);
            lastCharacters = fields.values().stream().mapToInt(PartialFieldTranslationTest::codePoints).sum();
            if (failNext) {
                failNext = false;
                throw new TranslationProviderException(AuditionTranslation.ERROR_HTTP, "down");
            }
            Map<String, String> out = new LinkedHashMap<>();
            fields.forEach((key, value) -> out.put(key, value == null ? "" : targetLocale + ":" + value));
            return new TranslationDocumentDraft(out, new ProviderUsage(1, 1, 1, lastCharacters));
        }
    }

    private static int codePoints(String value) {
        return value == null ? 0 : value.codePointCount(0, value.length());
    }

    private static final class MutableSource implements com.audition.platform.application.i18n.content.ContentTranslationSource {
        ContentSnapshot snapshot;

        @Override
        public String type() {
            return ContentTypes.AUDITION_POSTING;
        }

        @Override
        public Optional<ContentSnapshot> load(UUID contentId) {
            return Optional.of(new ContentSnapshot(
                    snapshot.contentType(), contentId, snapshot.sourceLocale(), snapshot.fields(),
                    snapshot.ownerUserId(), snapshot.agencyUserId()));
        }

        @Override
        public boolean canRead(ContentSnapshot snapshot, UUID viewer) {
            return true;
        }

        @Override
        public boolean canWrite(ContentSnapshot snapshot, UUID viewer) {
            return true;
        }
    }
}