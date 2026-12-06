package com.personalfinancehub.investment.stock.service;

import com.personalfinancehub.investment.stock.dto.FinnhubSearchResponse;
import com.personalfinancehub.investment.stock.dto.StockDetailsResponse;
import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import java.util.Collection;
import java.util.List;

public interface StockService {

    FinnhubSearchResponse.StockSymbol resolveTicker(String companyName);

    double getCurrentPrice(InvestmentMarket market, String exchange, String symbol);

    Collection<StockDetailsResponse> refreshAllStoredStocks();

    Collection<StockDetailsResponse> getStoredStocks();

    Collection<StockDetailsResponse> setStockListAndFetch(List<String> newNames);
}
