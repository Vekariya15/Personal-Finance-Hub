package com.personalfinancehub.dto;

import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.PaymentMethod;
import com.personalfinancehub.enums.TransactionType;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SaveFinancialTransactionRequest(

    @NotNull(message = "Transaction type is required")
    TransactionType transactionType,

    @NotNull(message = "Category is required")
    FinancialCategory category,

    @NotBlank(message = "Description is required")
    @Size(max = 150)
    String description,

    @NotNull(message = "Amount is required")
    @DecimalMin(
        value = "0.01",
        message = "Amount must be greater than zero"
    )
    @Digits(integer = 17, fraction = 2)
    BigDecimal amount,

    @NotNull(message = "Transaction date is required")
    LocalDate transactionDate,

    PaymentMethod paymentMethod,

    @Size(max = 100)
    String accountName,

    @Size(max = 1000)
    String notes

) {
}