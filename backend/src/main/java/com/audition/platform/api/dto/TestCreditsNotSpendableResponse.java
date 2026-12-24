package com.audition.platform.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class TestCreditsNotSpendableResponse {

    private final boolean success = false;
    private final String code = "TEST_CREDITS_NOT_SPENDABLE";
    private final String message;
    private final long requiredCredits;
    private final long spendableCredits;
    private final long testCredits;
    private final long shortfallCredits;

    public TestCreditsNotSpendableResponse(
            String message, long requiredCredits, long spendableCredits, long testCredits, long shortfallCredits) {
        this.message = message;
        this.requiredCredits = requiredCredits;
        this.spendableCredits = spendableCredits;
        this.testCredits = testCredits;
        this.shortfallCredits = shortfallCredits;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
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
        return shortfallCredits;
    }
}
