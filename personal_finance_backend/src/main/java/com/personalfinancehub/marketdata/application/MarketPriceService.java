package com.personalfinancehub.marketdata.application;

import com.personalfinancehub.asset.application.AssetService;
import com.personalfinancehub.asset.domain.Asset;
import com.personalfinancehub.common.error.DomainException;
import com.personalfinancehub.common.money.CurrencyCode;
import com.personalfinancehub.marketdata.api.UpsertMarketPriceRequest;
import com.personalfinancehub.marketdata.domain.MarketPrice;
import com.personalfinancehub.marketdata.domain.MarketPriceRepository;
import com.personalfinancehub.marketdata.domain.PriceSource;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MarketPriceService {

    private final MarketPriceRepository marketPriceRepository;
    private final AssetService assetService;

    public MarketPriceService(MarketPriceRepository marketPriceRepository, AssetService assetService) {
        this.marketPriceRepository = marketPriceRepository;
        this.assetService = assetService;
    }

    @Transactional(readOnly = true)
    public List<MarketPrice> listPrices(UUID userId, UUID assetId) {
        if (assetId != null) {
            assetService.getOwnedAsset(userId, assetId);
            return marketPriceRepository.findAllByUserIdAndAssetIdOrderByAsOfDesc(userId, assetId);
        }
        return marketPriceRepository.findAllByUserIdOrderByAsOfDesc(userId);
    }

    @Transactional(readOnly = true)
    public Optional<MarketPrice> findLatestPrice(UUID userId, UUID assetId, Instant asOf) {
        return marketPriceRepository.findTopByUserIdAndAssetIdAndAsOfLessThanEqualOrderByAsOfDesc(
                userId, assetId, asOf);
    }

    @Transactional
    public MarketPrice upsertManualPrice(UUID userId, UpsertMarketPriceRequest request) {
        Asset asset = assetService.getOwnedAsset(userId, request.assetId());
        String currency = new CurrencyCode(request.currency()).value();
        if (!asset.getQuoteCurrency().equals(currency)) {
            throw new DomainException(
                    "PRICE_CURRENCY_MISMATCH",
                    "Market price currency " + currency + " does not match asset quote currency "
                            + asset.getQuoteCurrency());
        }
        var normalizedPrice = request.price().setScale(8, RoundingMode.HALF_EVEN);
        MarketPrice entry = marketPriceRepository
                .findByUserIdAndAssetIdAndAsOfAndSource(userId, asset.getId(), request.asOf(), PriceSource.MANUAL)
                .map(existing -> {
                    existing.updatePrice(normalizedPrice, currency);
                    return existing;
                })
                .orElseGet(() -> new MarketPrice(
                        userId, asset.getId(), request.asOf(), normalizedPrice, currency, PriceSource.MANUAL));
        return marketPriceRepository.save(entry);
    }
}
