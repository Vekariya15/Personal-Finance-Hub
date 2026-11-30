package com.personalfinancehub.asset.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetRepository extends JpaRepository<Asset, UUID> {

    List<Asset> findAllByUserIdOrderBySymbolAsc(UUID userId);

    Optional<Asset> findByIdAndUserId(UUID id, UUID userId);

    @Query("""
            SELECT COUNT(a) > 0 FROM Asset a
            WHERE a.userId = :userId
              AND UPPER(a.symbol) = UPPER(:symbol)
              AND COALESCE(UPPER(a.exchange), '') = COALESCE(UPPER(:exchange), '')
              AND COALESCE(UPPER(a.network), '') = COALESCE(UPPER(:network), '')
              AND UPPER(a.quoteCurrency) = UPPER(:quoteCurrency)
            """)
    boolean existsDuplicateInstrument(
            @Param("userId") UUID userId,
            @Param("symbol") String symbol,
            @Param("exchange") String exchange,
            @Param("network") String network,
            @Param("quoteCurrency") String quoteCurrency);
}
