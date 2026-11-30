package com.personalfinancehub.currency.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.personalfinancehub.common.error.DomainException;
import com.personalfinancehub.currency.api.UpsertFxRateRequest;
import com.personalfinancehub.currency.domain.FxRate;
import com.personalfinancehub.currency.domain.FxRateRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FxRateServiceTest {

    @Mock
    private FxRateRepository fxRateRepository;

    private FxRateService fxRateService;
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        fxRateService = new FxRateService(fxRateRepository);
    }

    @Test
    void rejectsIdenticalBaseAndQuoteCurrency() {
        assertThatThrownBy(() -> fxRateService.upsertManualRate(
                        userId, new UpsertFxRateRequest("INR", "INR", LocalDate.of(2025, 1, 1), BigDecimal.ONE)))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void convertsSameCurrencyWithoutDatabaseLookup() {
        Optional<BigDecimal> converted = fxRateService.convert(
                userId, new BigDecimal("1250.50"), "INR", "INR", LocalDate.of(2025, 1, 1), 2);
        assertThat(converted).contains(new BigDecimal("1250.50"));
    }

    @Test
    void convertsUsdAndUsdtUsingCarryForwardUsdInrRate() {
        LocalDate tradeDate = LocalDate.of(2025, 2, 15);
        FxRate usdInr = new FxRate(userId, "USD", "INR", LocalDate.of(2025, 2, 1), new BigDecimal("84.50000000"), "MANUAL");
        when(fxRateRepository.findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
                        userId, "USDT", "INR", tradeDate))
                .thenReturn(Optional.empty());
        when(fxRateRepository.findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
                        userId, "INR", "USDT", tradeDate))
                .thenReturn(Optional.empty());
        when(fxRateRepository.findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
                        userId, "USD", "INR", tradeDate))
                .thenReturn(Optional.of(usdInr));

        Optional<BigDecimal> inrValue = fxRateService.convert(
                userId, new BigDecimal("100.00"), "USDT", "INR", tradeDate, 2);
        assertThat(inrValue).contains(new BigDecimal("8450.00"));
    }

    @Test
    void returnsEmptyWhenFxRateMissing() {
        LocalDate tradeDate = LocalDate.of(2025, 2, 15);
        when(fxRateRepository.findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
                        userId, "EUR", "INR", tradeDate))
                .thenReturn(Optional.empty());
        when(fxRateRepository.findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
                        userId, "INR", "EUR", tradeDate))
                .thenReturn(Optional.empty());

        assertThat(fxRateService.convert(userId, new BigDecimal("100"), "EUR", "INR", tradeDate, 2)).isEmpty();
    }
}
