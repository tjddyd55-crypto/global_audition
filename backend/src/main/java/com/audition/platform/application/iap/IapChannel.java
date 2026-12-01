package com.audition.platform.application.iap;

import java.util.Locale;

public enum IapChannel {
    GOOGLE_PLAY,
    APPLE_IAP;

    public static IapChannel parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("IAP channel is required");
        }
        String code = raw.trim().toUpperCase(Locale.ROOT);
        return switch (code) {
            case "GOOGLE_PLAY", "ANDROID" -> GOOGLE_PLAY;
            case "APPLE_IAP", "IOS", "APPLE" -> APPLE_IAP;
            default -> throw new IllegalArgumentException("Unsupported IAP channel: " + raw);
        };
    }
}