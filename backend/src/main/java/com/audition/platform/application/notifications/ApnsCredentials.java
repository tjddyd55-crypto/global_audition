package com.audition.platform.application.notifications;

/** APNs .p8 키 설정. 값이 비면 전송을 켜지 않는다. */
public record ApnsCredentials(
        String keyId,
        String teamId,
        String bundleId,
        String privateKeyPem,
        boolean production) {

    public boolean complete() {
        return notBlank(keyId) && notBlank(teamId) && notBlank(bundleId) && notBlank(privateKeyPem);
    }

    public String host() {
        return production ? "https://api.push.apple.com" : "https://api.sandbox.push.apple.com";
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
