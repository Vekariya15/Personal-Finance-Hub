package com.personalfinancehub.investment.transaction.service;

import com.personalfinancehub.investment.transaction.dto.StockTransactionRequest;
import com.personalfinancehub.investment.transaction.dto.StockTransactionResponse;
import com.personalfinancehub.investment.transaction.dto.StockTransactionsResponse;

public interface InvestmentStockTransactionService {

    StockTransactionsResponse getTransactions(Long holdingId);

    StockTransactionsResponse addTransaction(Long holdingId, StockTransactionRequest request);

    StockTransactionResponse updateTransaction(
            Long transactionId,
            StockTransactionRequest request);

    void deleteTransaction(Long transactionId);
}
