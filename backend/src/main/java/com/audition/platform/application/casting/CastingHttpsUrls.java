package com.audition.platform.application.casting;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;

/** 자료·회의 링크. https 만 허용하고 javascript/data 등 비HTTP 스킴은 거절한다. */
public final class CastingHttpsUrls {

    public static final int MAX_LENGTH = 500;

    private static final Set<String> BLOCKED_SCHEMES = Set.of(
            "javascript", "data", "vbscript", "file", "blob", "about");

    private CastingHttpsUrls() {
    }

    /** 비어 있으면 null. 값이 있는데 https 가 아니면 null. */
    public static String httpsOrNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_LENGTH || hasControl(trimmed)) {
            return null;
        }
        URI uri = parse(trimmed);
        if (uri == null || uri.getScheme() == null) {
            return null;
        }
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        if (BLOCKED_SCHEMES.contains(scheme) || !"https".equals(scheme)) {
            return null;
        }
        if (uri.getHost() == null || uri.getHost().isBlank() || uri.getRawUserInfo() != null) {
            return null;
        }
        int colon = trimmed.indexOf(':');
        return colon < 0 ? null : "https" + trimmed.substring(colon);
    }

    private static boolean hasControl(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c <= 0x20 || c == 0x7f || c == '\\') {
                return true;
            }
        }
        return false;
    }

    private static URI parse(String value) {
        try {
            return new URI(value);
        } catch (URISyntaxException ex) {
            return null;
        }
    }
}
