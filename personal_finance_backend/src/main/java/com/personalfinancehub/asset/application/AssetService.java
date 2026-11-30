package com.personalfinancehub.asset.application;

import com.personalfinancehub.asset.api.CreateAssetCategoryRequest;
import com.personalfinancehub.asset.api.CreateAssetRequest;
import com.personalfinancehub.asset.api.UpdateAssetRequest;
import com.personalfinancehub.asset.domain.Asset;
import com.personalfinancehub.asset.domain.AssetCategory;
import com.personalfinancehub.asset.domain.AssetCategoryRepository;
import com.personalfinancehub.asset.domain.AssetClass;
import com.personalfinancehub.asset.domain.AssetRepository;
import com.personalfinancehub.common.error.ConflictException;
import com.personalfinancehub.common.error.NotFoundException;
import com.personalfinancehub.common.money.CurrencyCode;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssetService {

    private final AssetRepository assetRepository;
    private final AssetCategoryRepository categoryRepository;

    public AssetService(AssetRepository assetRepository, AssetCategoryRepository categoryRepository) {
        this.assetRepository = assetRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<AssetCategory> listCategories(UUID userId) {
        return categoryRepository.findAllByUserIdOrderByNameAsc(userId);
    }

    @Transactional
    public AssetCategory createCategory(UUID userId, CreateAssetCategoryRequest request) {
        String code = request.code().trim().toUpperCase();
        if (categoryRepository.existsByUserIdAndCode(userId, code)) {
            throw new ConflictException("Asset category with code " + code + " already exists");
        }
        AssetCategory category = new AssetCategory(
                userId, code, request.name().trim(), trimToNull(request.description()));
        return categoryRepository.save(category);
    }

    @Transactional(readOnly = true)
    public List<Asset> listAssets(UUID userId) {
        return assetRepository.findAllByUserIdOrderBySymbolAsc(userId);
    }

    @Transactional(readOnly = true)
    public Asset getOwnedAsset(UUID userId, UUID assetId) {
        return assetRepository
                .findByIdAndUserId(assetId, userId)
                .orElseThrow(() -> new NotFoundException("Asset not found"));
    }

    @Transactional
    public Asset createAsset(UUID userId, CreateAssetRequest request) {
        if (request.categoryId() != null) {
            categoryRepository
                    .findByIdAndUserId(request.categoryId(), userId)
                    .orElseThrow(() -> new NotFoundException("Asset category not found"));
        }
        String symbol = request.symbol().trim().toUpperCase();
        String quoteCurrency = new CurrencyCode(request.quoteCurrency()).value();
        String exchange = trimToNullUpper(request.exchange());
        String network = trimToNull(request.network());

        if (assetRepository.existsDuplicateInstrument(userId, symbol, exchange, network, quoteCurrency)) {
            throw new ConflictException("Asset " + symbol + " (" + quoteCurrency + ") already exists");
        }

        short precision = request.quantityPrecision() != null
                ? request.quantityPrecision()
                : defaultPrecision(request.assetClass());

        Asset asset = new Asset(
                userId,
                request.categoryId(),
                request.assetClass(),
                symbol,
                request.name().trim(),
                quoteCurrency,
                trimToNullUpper(request.isin()),
                exchange,
                trimToNull(request.country()),
                network,
                precision);
        return assetRepository.save(asset);
    }

    @Transactional
    public Asset updateAsset(UUID userId, UUID assetId, UpdateAssetRequest request) {
        Asset asset = getOwnedAsset(userId, assetId);
        if (request.categoryId() != null) {
            categoryRepository
                    .findByIdAndUserId(request.categoryId(), userId)
                    .orElseThrow(() -> new NotFoundException("Asset category not found"));
        }
        asset.update(
                request.categoryId(),
                request.name() != null ? request.name().trim() : null,
                request.isin() != null ? request.isin().trim().toUpperCase() : null,
                request.exchange() != null ? request.exchange().trim().toUpperCase() : null,
                request.country() != null ? request.country().trim() : null,
                request.network() != null ? request.network().trim() : null,
                request.quantityPrecision(),
                request.active());
        return assetRepository.save(asset);
    }

    private static short defaultPrecision(AssetClass assetClass) {
        return switch (assetClass) {
            case CRYPTO, MUTUAL_FUND -> (short) 8;
            case US_STOCK, ETF, OTHER -> (short) 6;
            case INDIAN_STOCK -> (short) 0;
        };
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String trimToNullUpper(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().toUpperCase();
    }
}
