package com.personalfinancehub.marketdata.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.personalfinancehub.asset.application.AssetService;
import com.personalfinancehub.asset.domain.Asset;
import com.personalfinancehub.asset.domain.AssetClass;
import com.personalfinancehub.common.error.DomainException;
import com.personalfinancehub.marketdata.api.UpsertMarketPriceRequest;
import com.personalfinancehub.marketdata.domain.MarketPrice;
import com.personalfinancehub.marketdata.domain.MarketPriceRepository;
import com.personalfinancehub.marketdata.domain.PriceSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MarketPriceServiceTest {

    @Mock
    private MarketPriceRepository marketPriceRepository;

    @Mock
    private AssetService assetService;

    private MarketPriceService marketPriceService;
    private final UUID userId = UUID.randomUUID();
    private final UUID assetId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        marketPriceService = new MarketPriceService(marketPriceRepository, assetService);
    }

    @Test
    void rejectsPriceWhoseCurrencyDoesNotMatchAssetQuoteCurrency() {
        Asset reliance = new Asset(
                userId, null, AssetClass.INDIAN_STOCK, "RELIANCE", "Reliance Industries", "INR", null, "NSE", "India", null, (short) 0);
        when(assetService.getOwnedAsset(userId, assetId)).thenReturn(reliance);

        assertThatThrownBy(() -> marketPriceService.upsertManualPrice(
                        userId, new UpsertMarketPriceRequest(assetId, Instant.now(), new BigDecimal("2950.50"), "USD")))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void upsertsManualPriceWithNormalizedScale() {
        Asset aapl = new Asset(
                userId, null, AssetClass.US_STOCK, "AAPL", "Apple Inc.", "USD", null, "NASDAQ", "USA", null, (short) 6);
        when(assetService.getOwnedAsset(userId, assetId)).thenReturn(aapl);
        Instant asOf = Instant.parse("2025-03-01T10:00:00Z");
        when(marketPriceRepository.findByUserIdAndAssetIdAndAsOfAndSource(
                        userId, aapl.getId(), asOf, PriceSource.MANUAL))
                .thenReturn(Optional.empty());
        when(marketPriceRepository.save(any(MarketPrice.class))).thenAnswer(inv -> inv.getArgument(0));

        MarketPrice saved = marketPriceService.upsertManualPrice(
                userId, new UpsertMarketPriceRequest(assetId, asOf, new BigDecimal("225.4"), "usd"));

        assertThat(saved.getCurrency()).isEqualTo("USD");
        assertThat(saved.getPrice()).isEqualByComparingTo("225.40000000");
        assertThat(saved.getSource()).isEqualTo(PriceSource.MANUAL);
    }
}
