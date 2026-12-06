package com.personalfinancehub.bank.controller;

import com.personalfinancehub.bank.dto.BankStatementImportRequest;
import com.personalfinancehub.bank.dto.BankStatementImportResponse;
import com.personalfinancehub.bank.dto.BankStatementPreviewResponse;
import com.personalfinancehub.bank.service.BankStatementService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/bank-statements")
public class BankStatementController {

    private final BankStatementService service;

    public BankStatementController(BankStatementService service) {
        this.service = service;
    }

    @PostMapping(path = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BankStatementPreviewResponse> preview(
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(service.preview(file));
    }

    @PostMapping("/confirm")
    public ResponseEntity<BankStatementImportResponse> confirm(
            @Valid @RequestBody BankStatementImportRequest request) {
        return ResponseEntity.ok(service.importTransactions(request));
    }
}
