package com.personalfinancehub.investment.sip.dto;

import com.personalfinancehub.investment.sip.domain.SipFrequency;
import com.personalfinancehub.investment.sip.domain.SipPlanStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record SipPlanResponse(
        Long id,
        String schemeName,
        BigDecimal amount,
        String currencyCode,
        SipFrequency frequency,
        LocalDate startDate,
        LocalDate endDate,
        SipPlanStatus status,
        BigDecimal monthlyEquivalentAmount,
        LocalDate nextInstallmentDate) {
}
