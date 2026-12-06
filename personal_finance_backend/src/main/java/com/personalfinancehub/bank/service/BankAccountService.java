package com.personalfinancehub.bank.service;

import com.personalfinancehub.bank.dto.BankAccountRequest;
import com.personalfinancehub.bank.dto.BankAccountResponse;
import com.personalfinancehub.bank.dto.BankLedgerEntryRequest;
import com.personalfinancehub.bank.dto.BankLedgerEntryResponse;
import com.personalfinancehub.dto.FinancialTransactionResponse;
import java.util.List;

public interface BankAccountService {

    List<BankAccountResponse> getAccounts();

    BankAccountResponse createAccount(BankAccountRequest request);

    List<FinancialTransactionResponse> getTransactions(Long accountId);

    List<BankLedgerEntryResponse> getLedgerEntries(Long accountId);

    BankLedgerEntryResponse addLedgerEntry(Long accountId, BankLedgerEntryRequest request);
}
