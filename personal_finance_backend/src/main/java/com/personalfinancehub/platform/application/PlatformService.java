package com.personalfinancehub.platform.application;

import com.personalfinancehub.common.error.ConflictException;
import com.personalfinancehub.common.error.NotFoundException;
import com.personalfinancehub.platform.api.CreatePlatformRequest;
import com.personalfinancehub.platform.api.UpdatePlatformRequest;
import com.personalfinancehub.platform.domain.Platform;
import com.personalfinancehub.platform.domain.PlatformKind;
import com.personalfinancehub.platform.domain.PlatformRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlatformService {

    private final PlatformRepository platformRepository;

    public PlatformService(PlatformRepository platformRepository) {
        this.platformRepository = platformRepository;
    }

    @Transactional(readOnly = true)
    public List<Platform> listByUser(UUID userId) {
        return platformRepository.findAllByUserIdOrderByNameAsc(userId);
    }

    @Transactional(readOnly = true)
    public Platform getOwnedPlatform(UUID userId, UUID platformId) {
        return platformRepository
                .findByIdAndUserId(platformId, userId)
                .orElseThrow(() -> new NotFoundException("Platform not found"));
    }

    @Transactional
    public Platform create(UUID userId, CreatePlatformRequest request) {
        String normalizedCode = request.code().trim().toUpperCase();
        if (platformRepository.existsByUserIdAndCode(userId, normalizedCode)) {
            throw new ConflictException("Platform with code " + normalizedCode + " already exists");
        }
        Platform platform = new Platform(
                userId,
                normalizedCode,
                request.name().trim(),
                request.kind(),
                request.supportsEquity(),
                request.supportsMf(),
                request.supportsCrypto());
        return platformRepository.save(platform);
    }

    @Transactional
    public Platform update(UUID userId, UUID platformId, UpdatePlatformRequest request) {
        Platform platform = getOwnedPlatform(userId, platformId);
        String trimmedName = request.name() != null ? request.name().trim() : null;
        platform.update(
                trimmedName,
                request.kind(),
                request.supportsEquity(),
                request.supportsMf(),
                request.supportsCrypto(),
                request.active());
        return platformRepository.save(platform);
    }

    @Transactional
    public List<Platform> seedDefaults(UUID userId) {
        List<Platform> defaults = List.of(
                new Platform(userId, "ZERODHA", "Zerodha Kite", PlatformKind.BROKER, true, true, false),
                new Platform(userId, "KOTAK_NEO", "Kotak Neo", PlatformKind.BROKER, true, false, false),
                new Platform(userId, "INDMONEY", "INDmoney", PlatformKind.BROKER, true, true, false),
                new Platform(
                        userId, "CRYPTO_GENERIC", "Crypto Exchange / Wallet", PlatformKind.CRYPTO_EXCHANGE, false, false, true),
                new Platform(userId, "MANUAL", "Manual Ledger", PlatformKind.MANUAL, true, true, true));

        for (Platform candidate : defaults) {
            if (!platformRepository.existsByUserIdAndCode(userId, candidate.getCode())) {
                platformRepository.save(candidate);
            }
        }
        return platformRepository.findAllByUserIdOrderByNameAsc(userId);
    }
}
