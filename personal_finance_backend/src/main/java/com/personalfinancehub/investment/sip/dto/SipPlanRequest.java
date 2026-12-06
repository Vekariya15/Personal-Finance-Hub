package com.personalfinancehub.investment.sip.dto;

import com.personalfinancehub.investment.sip.domain.SipFrequency;
import com.personalfinancehub.investment.sip.domain.SipPlanStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record SipPlanRequest(
        @NotBlank @Size(max = 180) String schemeName,
        @NotNull @DecimalMin(value = "0", inclusive = false)
        @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotBlank @Pattern(regexp = "INR|USD") String currencyCode,
        @NotNull SipFrequency frequency,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @NotNull SipPlanStatus status) {
}
