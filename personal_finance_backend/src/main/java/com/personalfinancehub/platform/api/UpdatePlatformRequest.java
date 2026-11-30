package com.personalfinancehub.platform.api;

import com.personalfinancehub.platform.domain.PlatformKind;
import jakarta.validation.constraints.Size;

public record UpdatePlatformRequest(
        @Size(min = 1, max = 120) String name,
        PlatformKind kind,
        Boolean supportsEquity,
        Boolean supportsMf,
        Boolean supportsCrypto,
        Boolean active) {}
