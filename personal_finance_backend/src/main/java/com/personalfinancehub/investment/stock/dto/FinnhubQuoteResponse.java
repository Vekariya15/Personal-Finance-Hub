package com.personalfinancehub.investment.stock.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FinnhubQuoteResponse(
        @JsonProperty("c") double currentPrice,
        @JsonProperty("h") double highPrice,
        @JsonProperty("l") double lowPrice,
        @JsonProperty("o") double openPrice,
        @JsonProperty("pc") double previousClose) {
}
