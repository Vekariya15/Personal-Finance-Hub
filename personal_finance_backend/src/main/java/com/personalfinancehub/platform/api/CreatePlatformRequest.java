package com.personalfinancehub.platform.api;

import com.personalfinancehub.platform.domain.PlatformKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreatePlatformRequest(
        @NotBlank
        @Size(max = 32)
        @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "Code may only contain letters, digits, and underscores")
        String code,
        @NotBlank @Size(max = 120) String name,
        @NotNull PlatformKind kind,
        boolean supportsEquity,
        boolean supportsMf,
        boolean supportsCrypto) {}
