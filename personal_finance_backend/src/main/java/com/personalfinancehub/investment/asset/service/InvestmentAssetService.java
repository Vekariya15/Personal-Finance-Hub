package com.personalfinancehub.investment.asset.service;

import com.personalfinancehub.investment.asset.dto.InvestmentAssetRequest;
import com.personalfinancehub.investment.asset.dto.InvestmentAssetResponse;
import java.util.List;

/**
 * Stock asset business operations.
 */
public interface InvestmentAssetService {

    List<InvestmentAssetResponse> getAssets(String symbol);

    InvestmentAssetResponse createAsset(InvestmentAssetRequest request);
}
