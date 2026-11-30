package com.personalfinancehub.marketdata.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarketPriceRepository extends JpaRepository<MarketPrice, UUID> {

    List<MarketPrice> findAllByUserIdAndAssetIdOrderByAsOfDesc(UUID userId, UUID assetId);

    List<MarketPrice> findAllByUserIdOrderByAsOfDesc(UUID userId);

    Optional<MarketPrice> findByUserIdAndAssetIdAndAsOfAndSource(
            UUID userId, UUID assetId, Instant asOf, PriceSource source);

    Optional<MarketPrice> findTopByUserIdAndAssetIdAndAsOfLessThanEqualOrderByAsOfDesc(
            UUID userId, UUID assetId, Instant asOf);

    Optional<MarketPrice> findTopByAssetIdAndAsOfLessThanEqualOrderByAsOfDesc(UUID assetId, Instant asOf);

    List<MarketPrice> findAllByAssetIdAndAsOfBetweenOrderByAsOfAsc(UUID assetId, Instant from, Instant to);
}
