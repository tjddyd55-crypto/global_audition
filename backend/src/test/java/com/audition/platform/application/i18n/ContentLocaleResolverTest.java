package com.audition.platform.application.i18n;

import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionRepository;
import com.audition.platform.domain.audition.AuditionTranslation;
import com.audition.platform.domain.audition.AuditionTranslationAttemptRepository;
import com.audition.platform.domain.audition.AuditionTranslationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContentLocaleResolverTest {

    private final ContentLocaleResolver resolver = new ContentLocaleResolver(new LocaleRegistry());

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static MockHttpServletRequest request(String query, String header, String acceptLanguage) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        if (query != null) r.setParameter("locale", query);
        if (header != null) r.addHeader(ContentLocaleResolver.HEADER, header);
        if (acceptLanguage != null) r.addHeader(ContentLocaleResolver.ACCEPT_LANGUAGE, acceptLanguage);
        return r;
    }

    @Test
    void explicitSignalsWinOverAcceptLanguage() {
        assertThat(resolver.resolve(request("mn", "ja", "ko"))).isEqualTo("mn");
        assertThat(resolver.resolve(request(null, "ja", "ko"))).isEqualTo("ja");
    }

    @Test
    void acceptLanguageIsUsedWhenNoExplicitSignal() {
        assertThat(resolver.resolve(request(null, null, "ko-KR,ko;q=0.9,en;q=0.8"))).isEqualTo("ko");
        assertThat(resolver.resolve(request(null, null, "xx;q=1.0, zh-TW;q=0.5"))).isEqualTo("zh-TW");
        assertThat(resolver.resolve(request(null, null, "en;q=0.2, ko;q=0.9"))).isEqualTo("ko");
    }

    @Test
    void fallsBackToViewingDefaultWithoutUsableSignal() {
        String fallback = new LocaleRegistry().viewingDefault();
        assertThat(resolver.resolve(request(null, null, null))).isEqualTo(fallback);
        assertThat(resolver.resolve(request(null, null, "xx, *"))).isEqualTo(fallback);
        assertThat(resolver.resolve(request(null, null, ";;;q=abc"))).isEqualTo(fallback);
    }

    @Test
    void koreanBrowserSeesKoreanOriginalTitleEvenWhenEnglishTranslationExists() {
        AuditionTranslationRepository translations = mock(AuditionTranslationRepository.class);
        AuditionLocalizationService service = new AuditionLocalizationService(
                translations, mock(AuditionRepository.class), resolver, mock(AuditionTranslationAttemptRepository.class));
        Audition audition = new Audition();
        audition.setId(UUID.randomUUID());
        audition.setTitle("2027 K-POP 연습생 공개 오디션");
        audition.setDefaultLocale("ko");
        AuditionTranslation english = new AuditionTranslation();
        english.setAuditionId(audition.getId());
        english.setLocale("en");
        english.setTitle("2027 K-POP Trainee Open Audition");
        english.setStatus(AuditionTranslation.STATUS_COMPLETED);
        when(translations.findByAuditionIdAndLocale(any(), anyString())).thenReturn(Optional.empty());
        when(translations.findByAuditionIdAndLocale(audition.getId(), "en")).thenReturn(Optional.of(english));

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request(null, null, "ko-KR,ko;q=0.9")));
        assertThat(service.titleForViewer(audition)).isEqualTo("2027 K-POP 연습생 공개 오디션");

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request(null, null, "en-US,en;q=0.9")));
        assertThat(service.titleForViewer(audition)).isEqualTo("2027 K-POP Trainee Open Audition");
    }
}
