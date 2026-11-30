package com.personalfinancehub.mapper;

import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.dto.SaveFinancialTransactionRequest;
import com.personalfinancehub.entity.FinancialTransaction;

import org.springframework.stereotype.Component;

import java.math.RoundingMode;

@Component
public class FinancialTransactionMapper {

    public FinancialTransaction toEntity(
            SaveFinancialTransactionRequest request) {

        FinancialTransaction transaction = new FinancialTransaction();

        updateEntity(request, transaction);

        transaction.setCurrencyCode("INR");

        return transaction;
    }

    public void updateEntity(
            SaveFinancialTransactionRequest request,
            FinancialTransaction transaction) {

        transaction.setTransactionType(request.transactionType());

        transaction.setCategory(request.category());

        transaction.setDescription(
                request.description().trim()
        );

        transaction.setAmount(
                request.amount().setScale(2, RoundingMode.UNNECESSARY)
        );

        transaction.setTransactionDate(
                request.transactionDate()
        );

        transaction.setPaymentMethod(
                request.paymentMethod()
        );

        transaction.setAccountName(
                normalizeOptionalText(request.accountName())
        );

        transaction.setNotes(
                normalizeOptionalText(request.notes())
        );
    }

    public FinancialTransactionResponse toResponse(
            FinancialTransaction transaction) {

        return new FinancialTransactionResponse(

                transaction.getId(),

                transaction.getTransactionType(),

                transaction.getCategory(),

                transaction.getDescription(),

                transaction.getAmount().toPlainString(),

                transaction.getCurrencyCode(),

                transaction.getTransactionDate(),

                transaction.getPaymentMethod(),

                transaction.getAccountName(),

                transaction.getNotes(),

                transaction.getCreatedAt(),

                transaction.getUpdatedAt()
        );
    }

    private String normalizeOptionalText(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}