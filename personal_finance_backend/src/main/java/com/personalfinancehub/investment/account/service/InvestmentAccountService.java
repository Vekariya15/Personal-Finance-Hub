package com.personalfinancehub.investment.account.service;

import com.personalfinancehub.investment.account.dto.InvestmentAccountRequest;
import com.personalfinancehub.investment.account.dto.InvestmentAccountResponse;
import java.util.List;

/**
 * Investment account business operations.
 */
public interface InvestmentAccountService {

    List<InvestmentAccountResponse> getAccounts(String platformCode);

    InvestmentAccountResponse createAccount(InvestmentAccountRequest request);

    InvestmentAccountResponse updateAccount(Long id, InvestmentAccountRequest request);

    void deactivateAccount(Long id);
}
