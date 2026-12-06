package com.personalfinancehub.investment.asset.service.impl;

import com.personalfinancehub.investment.asset.dto.InvestmentAssetRequest;
import com.personalfinancehub.investment.asset.dto.InvestmentAssetResponse;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import com.personalfinancehub.investment.asset.entity.InvestmentAsset;
import com.personalfinancehub.investment.asset.repository.InvestmentAssetRepository;
import com.personalfinancehub.investment.asset.service.InvestmentAssetService;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements stock asset registration and lookup.
 */
@Service
@Transactional(readOnly = true)
public class InvestmentAssetServiceImpl implements InvestmentAssetService {

    private final InvestmentAssetRepository assetRepository;

    public InvestmentAssetServiceImpl(InvestmentAssetRepository assetRepository) {
        this.assetRepository = assetRepository;
    }

    @Override
    public List<InvestmentAssetResponse> getAssets(String symbol) {
        List<InvestmentAsset> assets = symbol == null || symbol.isBlank()
                ? assetRepository.findAllByOrderBySymbolAsc()
                : assetRepository.findAllBySymbolContainingIgnoreCaseOrderBySymbolAsc(
                        symbol.trim());
        return assets.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public InvestmentAssetResponse createAsset(InvestmentAssetRequest request) {
        String symbol = request.symbol().trim().toUpperCase(Locale.ROOT);
        String exchange = request.exchange().trim().toUpperCase(Locale.ROOT);
        String currency = request.currencyCode().trim().toUpperCase(Locale.ROOT);
        InvestmentAssetType assetType = request.assetType() == null
                ? (request.market().name().equals("INDIA")
                        ? InvestmentAssetType.INDIAN_STOCK
                        : InvestmentAssetType.US_STOCK)
                : request.assetType();
        if (assetRepository.findBySymbolIgnoreCaseAndExchangeIgnoreCase(symbol, exchange)
                .isPresent()) {
            throw new IllegalArgumentException(
                    "Asset already exists for " + symbol + " on " + exchange);
        }
        validateMarketCurrency(request.market().name(), currency);
        validateAsset(request.market(), assetType, exchange);
        InvestmentAsset saved = assetRepository.save(new InvestmentAsset(
                symbol,
                request.assetName().trim(),
                exchange,
                request.market(),
                currency,
                assetType));
        return toResponse(saved);
    }

    private void validateMarketCurrency(String market, String currency) {
        String expectedCurrency = "INDIA".equals(market) ? "INR" : "USD";
        if (!expectedCurrency.equals(currency)) {
            throw new IllegalArgumentException(
                    market + " stocks must use " + expectedCurrency);
        }
    }

    private void validateAsset(
            com.personalfinancehub.investment.asset.domain.InvestmentMarket market,
            InvestmentAssetType assetType,
            String exchange) {
        boolean valid = switch (assetType) {
            case INDIAN_STOCK -> market.name().equals("INDIA")
                    && (exchange.equals("NSE") || exchange.equals("BSE"));
            case MUTUAL_FUND -> market.name().equals("INDIA")
                    && exchange.equals("MUTUAL_FUND");
            case US_STOCK -> market.name().equals("US")
                    && (exchange.equals("NASDAQ") || exchange.equals("NYSE"));
            case CRYPTO -> market.name().equals("US") && exchange.equals("CRYPTO");
            case BOND -> exchange.equals("BOND");
        };
        if (!valid) {
            throw new IllegalArgumentException(
                    "Asset class, market, and exchange must match.");
        }
    }

    private InvestmentAssetResponse toResponse(InvestmentAsset asset) {
        return new InvestmentAssetResponse(
                asset.getId(),
                asset.getSymbol(),
                asset.getAssetName(),
                asset.getExchange(),
                asset.getMarket(),
                asset.getAssetType(),
                asset.getCurrencyCode());
    }
}
