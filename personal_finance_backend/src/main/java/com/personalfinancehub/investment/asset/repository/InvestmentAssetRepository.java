package com.personalfinancehub.investment.asset.repository;

import com.personalfinancehub.investment.asset.entity.InvestmentAsset;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for stock assets.
 */
public interface InvestmentAssetRepository extends JpaRepository<InvestmentAsset, Long> {

    Optional<InvestmentAsset> findBySymbolIgnoreCaseAndExchangeIgnoreCase(
            String symbol,
            String exchange);

    List<InvestmentAsset> findAllBySymbolContainingIgnoreCaseOrderBySymbolAsc(
            String symbol);

    List<InvestmentAsset> findAllByOrderBySymbolAsc();
}
