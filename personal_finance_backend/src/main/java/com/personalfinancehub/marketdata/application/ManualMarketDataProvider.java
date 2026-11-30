package com.personalfinancehub.marketdata.application;

import com.personalfinancehub.common.money.CurrencyCode;
import com.personalfinancehub.marketdata.MarketDataProvider;
import com.personalfinancehub.marketdata.domain.MarketPrice;
import com.personalfinancehub.marketdata.domain.MarketPriceRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ManualMarketDataProvider implements MarketDataProvider {

    private final MarketPriceRepository marketPriceRepository;

    public ManualMarketDataProvider(MarketPriceRepository marketPriceRepository) {
        this.marketPriceRepository = marketPriceRepository;
    }

    @Override
    public Optional<Quote> latest(UUID assetId, Instant asOf) {
        return marketPriceRepository
                .findTopByAssetIdAndAsOfLessThanEqualOrderByAsOfDesc(assetId, asOf)
                .map(ManualMarketDataProvider::toQuote);
    }

    @Override
    public List<Quote> history(UUID assetId, Instant from, Instant to) {
        return marketPriceRepository
                .findAllByAssetIdAndAsOfBetweenOrderByAsOfAsc(assetId, from, to)
                .stream()
                .map(ManualMarketDataProvider::toQuote)
                .toList();
    }

    private static Quote toQuote(MarketPrice mp) {
        return new Quote(
                mp.getAssetId(),
                mp.getAsOf(),
                mp.getPrice(),
                new CurrencyCode(mp.getCurrency()),
                mp.getSource().name());
    }
}
