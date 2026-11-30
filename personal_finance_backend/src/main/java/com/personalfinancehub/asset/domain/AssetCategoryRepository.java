package com.personalfinancehub.asset.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetCategoryRepository extends JpaRepository<AssetCategory, UUID> {

    List<AssetCategory> findAllByUserIdOrderByNameAsc(UUID userId);

    Optional<AssetCategory> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserIdAndCode(UUID userId, String code);
}
