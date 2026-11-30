package com.personalfinancehub.platform.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformRepository extends JpaRepository<Platform, UUID> {

    List<Platform> findAllByUserIdOrderByNameAsc(UUID userId);

    Optional<Platform> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserIdAndCode(UUID userId, String code);
}
