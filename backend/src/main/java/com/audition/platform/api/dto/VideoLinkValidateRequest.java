package com.audition.platform.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VideoLinkValidateRequest(
        @NotBlank @Size(max = 2048) String url,
        @Size(max = 32) String purpose
) {}
