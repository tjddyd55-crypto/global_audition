package com.audition.platform.application.storage;

import org.springframework.util.StringUtils;

/**
 * 업로드 응답 URL — CDN({@code app.r2.public-url}) 또는 백엔드 프록시({@code app.public-base-url}).
 */
public final class PublicR2DeliveryUrls {

    private PublicR2DeliveryUrls() {
    }

    public static boolean canDeliver(String r2PublicUrl, String appPublicBaseUrl) {
        return StringUtils.hasText(r2PublicUrl) || StringUtils.hasText(appPublicBaseUrl);
    }

    public static String publicUrlFor(String key, String r2PublicUrl, String appPublicBaseUrl) {
        if (StringUtils.hasText(r2PublicUrl)) {
            String base = r2PublicUrl.trim().replaceAll("/+$", "");
            return base + "/" + key;
        }
        String base = appPublicBaseUrl.trim().replaceAll("/+$", "");
        return base + PublicR2AssetService.PROXY_PATH_PREFIX + key;
    }
}