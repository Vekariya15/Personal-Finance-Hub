package com.personalfinancehub.asset.api;

import com.personalfinancehub.asset.domain.Asset;
import com.personalfinancehub.asset.domain.AssetClass;
import java.time.Instant;
import java.util.UUID;

public record AssetResponse(
        UUID id,
        UUID categoryId,
        AssetClass assetClass,
        String symbol,
        String name,
        String quoteCurrency,
        String isin,
        String exchange,
        String country,
        String network,
        short quantityPrecision,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    public static AssetResponse from(Asset asset) {
        return new AssetResponse(
                asset.getId(),
                asset.getCategoryId(),
                asset.getAssetClass(),
                asset.getSymbol(),
                asset.getName(),
                asset.getQuoteCurrency(),
                asset.getIsin(),
                asset.getExchange(),
                asset.getCountry(),
                asset.getNetwork(),
                asset.getQuantityPrecision(),
                asset.isActive(),
                asset.getCreatedAt(),
                asset.getUpdatedAt());
    }
}
