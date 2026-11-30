package com.personalfinancehub.currency.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FxRateRepository extends JpaRepository<FxRate, UUID> {

    List<FxRate> findAllByUserIdOrderByAsOfDateDescBaseCurrencyAsc(UUID userId);

    Optional<FxRate> findByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateAndSource(
            UUID userId, String baseCurrency, String quoteCurrency, LocalDate asOfDate, String source);

    Optional<FxRate> findTopByUserIdAndBaseCurrencyAndQuoteCurrencyAndAsOfDateLessThanEqualOrderByAsOfDateDesc(
            UUID userId, String baseCurrency, String quoteCurrency, LocalDate asOfDate);
}
