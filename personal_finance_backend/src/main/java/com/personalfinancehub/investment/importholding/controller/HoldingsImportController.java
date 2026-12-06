package com.personalfinancehub.investment.importholding.controller;

import com.personalfinancehub.investment.importholding.dto.HoldingImportConfirmationResponse;
import com.personalfinancehub.investment.importholding.dto.HoldingImportPreviewResponse;
import com.personalfinancehub.investment.importholding.dto.HoldingImportRowUpdateRequest;
import com.personalfinancehub.investment.importholding.service.HoldingsImportService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * REST endpoints for staged and confirmed holdings imports.
 */
@RestController
@RequestMapping("/api/v1/investments/imports")
public class HoldingsImportController {

    private final HoldingsImportService importService;

    public HoldingsImportController(HoldingsImportService importService) {
        this.importService = importService;
    }

    @PostMapping(path = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<HoldingImportPreviewResponse> preview(
            @RequestParam Long accountId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate snapshotDate,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(importService.preview(accountId, snapshotDate, file));
    }

    @GetMapping("/{importId}")
    public ResponseEntity<HoldingImportPreviewResponse> getPreview(
            @PathVariable Long importId) {
        return ResponseEntity.ok(importService.getPreview(importId));
    }

    @PutMapping("/{importId}/rows/{rowId}")
    public ResponseEntity<HoldingImportPreviewResponse> updatePreviewRow(
            @PathVariable Long importId,
            @PathVariable Long rowId,
            @jakarta.validation.Valid @RequestBody HoldingImportRowUpdateRequest request) {
        return ResponseEntity.ok(importService.updatePreviewRow(importId, rowId, request));
    }

    @PostMapping("/{importId}/confirm")
    public ResponseEntity<HoldingImportConfirmationResponse> confirm(
            @PathVariable Long importId) {
        return ResponseEntity.ok(importService.confirm(importId));
    }

    @DeleteMapping("/snapshots/{snapshotId}")
    public ResponseEntity<Void> deleteSnapshot(@PathVariable Long snapshotId) {
        importService.deleteSnapshot(snapshotId);
        return ResponseEntity.noContent().build();
    }
}
