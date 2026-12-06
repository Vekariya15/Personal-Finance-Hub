package com.personalfinancehub.bank.service;

import com.personalfinancehub.bank.dto.BankStatementImportRequest;
import com.personalfinancehub.bank.dto.BankStatementImportResponse;
import com.personalfinancehub.bank.dto.BankStatementPreviewResponse;
import org.springframework.web.multipart.MultipartFile;

public interface BankStatementService {

    BankStatementPreviewResponse preview(MultipartFile file);

    BankStatementImportResponse importTransactions(BankStatementImportRequest request);
}
