package com.personalfinancehub.currency.api;

import com.personalfinancehub.currency.domain.FxRate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record FxRateResponse(
        UUID id,
        String baseCurrency,
        String quoteCurrency,
        LocalDate asOfDate,
        BigDecimal rate,
        String source,
        Instant createdAt) {

    public static FxRateResponse from(FxRate fxRate) {
        return new FxRateResponse(
                fxRate.getId(),
                fxRate.getBaseCurrency(),
                fxRate.getQuoteCurrency(),
                fxRate.getAsOfDate(),
                fxRate.getRate(),
                fxRate.getSource(),
                fxRate.getCreatedAt());
    }
}
