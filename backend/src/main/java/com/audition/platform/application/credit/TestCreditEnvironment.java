package com.audition.platform.application.credit;

/**
 * 결제 원장 환경 중 실매출이 아닌 테스트 지급을 판별한다.
 * NULL·LIVE 는 운영 소비 가능 잔액으로 본다.
 */
public final class TestCreditEnvironment {

    public static final String MOCK = "MOCK";
    public static final String TEST = "TEST";
    public static final String LIVE = "LIVE";

    private TestCreditEnvironment() {
    }

    public static boolean restricted(String environment) {
        if (environment == null || environment.isBlank()) {
            return false;
        }
        String normalized = environment.trim().toUpperCase();
        return MOCK.equals(normalized) || TEST.equals(normalized);
    }

    public static String normalize(String environment) {
        if (environment == null || environment.isBlank()) {
            return null;
        }
        return environment.trim().toUpperCase();
    }
}
