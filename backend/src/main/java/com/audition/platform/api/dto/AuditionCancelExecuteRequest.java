package com.audition.platform.api.dto;

import jakarta.validation.constraints.NotBlank;

public class AuditionCancelExecuteRequest {

    @NotBlank
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}