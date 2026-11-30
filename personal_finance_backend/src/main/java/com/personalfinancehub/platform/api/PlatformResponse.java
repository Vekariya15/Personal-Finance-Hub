package com.personalfinancehub.platform.api;

import com.personalfinancehub.platform.domain.Platform;
import com.personalfinancehub.platform.domain.PlatformKind;
import java.time.Instant;
import java.util.UUID;

public record PlatformResponse(
        UUID id,
        String code,
        String name,
        PlatformKind kind,
        boolean supportsEquity,
        boolean supportsMf,
        boolean supportsCrypto,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static PlatformResponse from(Platform platform) {
        return new PlatformResponse(
                platform.getId(),
                platform.getCode(),
                platform.getName(),
                platform.getKind(),
                platform.isSupportsEquity(),
                platform.isSupportsMf(),
                platform.isSupportsCrypto(),
                platform.isActive(),
                platform.getCreatedAt(),
                platform.getUpdatedAt());
    }
}
