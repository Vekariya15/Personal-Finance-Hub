package com.personalfinancehub.investment.stock.controller;

import com.personalfinancehub.investment.stock.dto.StockDetailsResponse;
import com.personalfinancehub.investment.stock.service.StockService;
import java.util.Collection;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stocks")
@CrossOrigin(origins = "*")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping
    public Collection<StockDetailsResponse> getStocks() {
        return stockService.getStoredStocks();
    }

    @PostMapping(path = "/list", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Collection<StockDetailsResponse> setStockList(
            @RequestBody List<String> stockNames) {
        return stockService.setStockListAndFetch(stockNames);
    }

    @PostMapping("/refresh")
    public Collection<StockDetailsResponse> refreshStocks() {
        return stockService.refreshAllStoredStocks();
    }
}
