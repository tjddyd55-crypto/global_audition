package com.audition.platform.application.storage;

import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/**
 * 공개 R2 프록시에서 허용하는 객체 키만 통과시킵니다.
 * {@link ImageUploadDirectory} 접두사와 업로드 경로 규칙만 허용하며, 계약·비공개 경로는 거부합니다.
 */
public final class PublicR2AssetKeyPolicy {

    private static final int MAX_KEY_LENGTH = 512;

    private PublicR2AssetKeyPolicy() {
    }

    /**
     * HTTP 경로 세그먼트(선행 슬래시 없음)를 R2 객체 키로 정규화합니다.
     *
     * @return 유효하면 키, 아니면 null
     */
    public static String normalizePathToKey(String rawPath) {
        if (!StringUtils.hasText(rawPath)) {
            return null;
        }
        String path = rawPath.trim();
        if (path.startsWith("/")) {
            path = path.substring(1);
        }
        if (path.contains("\\") || path.contains("..")) {
            return null;
        }
        try {
            path = java.net.URLDecoder.decode(path, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (path.contains("..") || path.contains("\\")) {
            return null;
        }
        if (path.length() > MAX_KEY_LENGTH) {
            return null;
        }
        return isAllowedObjectKey(path) ? path : null;
    }

    public static boolean isAllowedObjectKey(String key) {
        if (!StringUtils.hasText(key)) {
            return false;
        }
        String k = key.trim();
        if (k.startsWith("/") || k.contains("..") || k.contains("\\")) {
            return false;
        }
        if (k.length() > MAX_KEY_LENGTH) {
            return false;
        }
        String lower = k.toLowerCase(Locale.ROOT);
        if (lower.startsWith("contracts/")) {
            return false;
        }
        return Arrays.stream(ImageUploadDirectory.values())
                .anyMatch(dir -> k.startsWith(dir.keyPrefix()));
    }
}