package com.audition.platform.application.i18n;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.util.Locale;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 오디션 오버레이용 콘텐츠 로케일.
 * 우선순위: {@code locale} 쿼리 → {@code X-Content-Locale} → {@code Accept-Language}(q 순, 지원 언어 중 첫 번째) → 기본값(en).
 * 앱·웹 클라이언트는 X-Content-Locale 을 보내고, 그 밖의 호출(SSR·공유 미리보기·외부 클라이언트)은
 * 브라우저 언어를 따른다. 요청 언어 번역이 없으면 오버레이 단계에서 원문으로 돌아간다. 저장된 원문 로케일은 바꾸지 않는다.
 */
@Component
public class ContentLocaleResolver {

    public static final String QUERY_PARAM = "locale";
    public static final String HEADER = "X-Content-Locale";
    public static final String ACCEPT_LANGUAGE = "Accept-Language";

    private final LocaleRegistry localeRegistry;

    public ContentLocaleResolver(LocaleRegistry localeRegistry) {
        this.localeRegistry = localeRegistry;
    }

    public String resolve() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return localeRegistry.viewingDefault();
        }
        return resolve(attrs.getRequest());
    }

    /**
     * 요청에 명시된 로케일(query · X-Content-Locale · Accept-Language)만. 없으면 null —
     * 로그인 회원 API 는 이때 회원 언어로 대체한다.
     */
    public String resolveExplicit() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return null;
        }
        String resolved = resolve(attrs.getRequest(), null);
        return resolved;
    }

    public String resolve(HttpServletRequest request) {
        String resolved = resolve(request, null);
        return resolved != null ? resolved : localeRegistry.viewingDefault();
    }

    private String resolve(HttpServletRequest request, String fallback) {
        if (request == null) {
            return fallback;
        }
        String query = request.getParameter(QUERY_PARAM);
        if (ContentLocales.isSupported(query)) {
            return ContentLocales.normalize(query);
        }
        String header = request.getHeader(HEADER);
        if (ContentLocales.isSupported(header)) {
            return ContentLocales.normalize(header);
        }
        String accepted = fromAcceptLanguage(request.getHeader(ACCEPT_LANGUAGE));
        if (accepted != null) {
            return accepted;
        }
        return fallback;
    }

    /** q 가중치 순으로 정렬된 Accept-Language 중 지원 언어의 첫 번째. 없거나 형식이 틀리면 null. */
    static String fromAcceptLanguage(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        try {
            for (Locale.LanguageRange range : Locale.LanguageRange.parse(header)) {
                String tag = range.getRange();
                if (range.getWeight() > 0 && !"*".equals(tag) && ContentLocales.isSupported(tag)) {
                    return ContentLocales.normalize(tag);
                }
            }
        } catch (IllegalArgumentException ignored) {
            return null;
        }
        return null;
    }
}
