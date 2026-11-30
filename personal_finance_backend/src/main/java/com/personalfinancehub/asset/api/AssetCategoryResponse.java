package com.personalfinancehub.asset.api;

import com.personalfinancehub.asset.domain.AssetCategory;
import java.time.Instant;
import java.util.UUID;

public record AssetCategoryResponse(
        UUID id, String code, String name, String description, Instant createdAt, Instant updatedAt) {

    public static AssetCategoryResponse from(AssetCategory category) {
        return new AssetCategoryResponse(
                category.getId(),
                category.getCode(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt(),
                category.getUpdatedAt());
    }
}
