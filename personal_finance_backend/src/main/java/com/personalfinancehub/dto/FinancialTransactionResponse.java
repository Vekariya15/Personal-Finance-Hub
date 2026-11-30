package com.personalfinancehub.dto;

import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.PaymentMethod;
import com.personalfinancehub.enums.TransactionType;

import java.time.Instant;
import java.time.LocalDate;

public record FinancialTransactionResponse(

    Long id,

    TransactionType transactionType,

    FinancialCategory category,

    String description,

    String amount,

    String currencyCode,

    LocalDate transactionDate,

    PaymentMethod paymentMethod,

    String accountName,

    String notes,

    Instant createdAt,

    Instant updatedAt

) {
}