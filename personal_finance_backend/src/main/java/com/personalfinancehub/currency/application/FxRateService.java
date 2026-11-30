package com.personalfinancehub.currency.application;

import com.personalfinancehub.common.error.DomainException;
import com.personalfinancehub.common.money.CurrencyCode;
import com.personalfinancehub.currency.api.UpsertFxRateRequest;
import com.personalfinancehub.currency.domain.FxRate;
import com.personalfinancehub.currency.domain.FxRateRepository;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FxRateService {

    private static final String MANUAL_SOURCE = "MANUAL";
    private final FxRateRepository fxRateRepository;

    public FxRateService(FxRateRepository fxRateRepository) {
        this.fxRateRepository = fxRateRepository;
    }

    @Transactional(readOnly = true)
    public List<FxRate> listByUser(UUID userId) {
        return fxRateRepository.findAllByUserIdOrderByAsOfDateDescBaseCurrencyAsc(userId);
    }

    @Transactional
    public FxRate upsertManualRate(UUID userId, UpsertFxRateRequest request) {
        String base = new CurrencyCode(request.baseCurrency()).value();
        String quote = new CurrencyCode(request.quoteCurrency()).value();
        if (base.equals(quote)) {
            throw new DomainException("INVALID_FX_PAIR", "Base and quote currencies must differ");
        }
        BigDecimal normalizedRate = request.rate().setScale(8, RoundingMode.HALF_EVEN);
        FxRate entry = fxRateRepository
                .findByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateAndSource(
                        userId, base, quote, request.asOfDate(), MANUAL_SOURCE)
                .map(existing -> {
                    existing.updateRate(normalizedRate);
                    return existing;
                })
                .orElseGet(() -> new FxRate(userId, base, quote, request.asOfDate(), normalizedRate, MANUAL_SOURCE));
        return fxRateRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Optional<BigDecimal> findRate(UUID userId, String fromCurrency, String toCurrency, LocalDate asOfDate) {
        String from = new CurrencyCode(fromCurrency).value();
        String to = new CurrencyCode(toCurrency).value();
        if (from.equals(to)) {
            return Optional.of(BigDecimal.ONE);
        }

        Optional<BigDecimal> direct = lookupCarryForward(userId, from, to, asOfDate);
        if (direct.isPresent()) {
            return direct;
        }

        // Documented USD stablecoin peg fallback when no dedicated USDT/USDC rate is entered.
        if (isUsdPegged(from) && !isUsdPegged(to)) {
            return lookupCarryForward(userId, "USD", to, asOfDate);
        }
        if (!isUsdPegged(from) && isUsdPegged(to)) {
            return lookupCarryForward(userId, from, "USD", asOfDate);
        }
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public Optional<BigDecimal> convert(
            UUID userId, BigDecimal amount, String fromCurrency, String toCurrency, LocalDate asOfDate, int targetScale) {
        if (amount == null) {
            return Optional.empty();
        }
        return findRate(userId, fromCurrency, toCurrency, asOfDate)
                .map(rate -> amount.multiply(rate, MathContext.DECIMAL128).setScale(targetScale, RoundingMode.HALF_EVEN));
    }

    private Optional<BigDecimal> lookupCarryForward(UUID userId, String base, String quote, LocalDate asOfDate) {
        Optional<FxRate> direct =
                fxRateRepository.findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
                        userId, base, quote, asOfDate);
        if (direct.isPresent()) {
            return Optional.of(direct.get().getRate());
        }
        return fxRateRepository
                .findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
                        userId, quote, base, asOfDate)
                .map(inverse -> BigDecimal.ONE.divide(inverse.getRate(), MathContext.DECIMAL128));
    }

    private static boolean isUsdPegged(String currency) {
        return "USDT".equals(currency) || "USDC".equals(currency);
    }
}
