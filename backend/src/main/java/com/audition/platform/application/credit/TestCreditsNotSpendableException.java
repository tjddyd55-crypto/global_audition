package com.audition.platform.application.credit;

public class TestCreditsNotSpendableException extends RuntimeException {

    public static final String CODE = "TEST_CREDITS_NOT_SPENDABLE";

    private final long requiredCredits;
    private final long spendableCredits;
    private final long testCredits;

    public TestCreditsNotSpendableException(long requiredCredits, long spendableCredits, long testCredits) {
        super("테스트 결제로 지급된 크레딧은 운영 서비스에 사용할 수 없습니다.");
        this.requiredCredits = requiredCredits;
        this.spendableCredits = spendableCredits;
        this.testCredits = testCredits;
    }

    public long getRequiredCredits() {
        return requiredCredits;
    }

    public long getSpendableCredits() {
        return spendableCredits;
    }

    public long getTestCredits() {
        return testCredits;
    }

    public long getShortfallCredits() {
        return Math.max(0, requiredCredits - spendableCredits);
    }
}
