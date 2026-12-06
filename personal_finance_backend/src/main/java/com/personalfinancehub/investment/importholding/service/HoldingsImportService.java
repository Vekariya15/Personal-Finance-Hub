package com.personalfinancehub.investment.importholding.service;

import com.personalfinancehub.investment.importholding.dto.HoldingImportConfirmationResponse;
import com.personalfinancehub.investment.importholding.dto.HoldingImportPreviewResponse;
import com.personalfinancehub.investment.importholding.dto.HoldingImportRowUpdateRequest;
import java.time.LocalDate;
import org.springframework.web.multipart.MultipartFile;

/**
 * Preview and confirmation workflow for broker holdings files.
 */
public interface HoldingsImportService {

    HoldingImportPreviewResponse preview(
            Long accountId,
            LocalDate snapshotDate,
            MultipartFile file);

    HoldingImportPreviewResponse getPreview(Long importId);

    HoldingImportPreviewResponse updatePreviewRow(
            Long importId,
            Long rowId,
            HoldingImportRowUpdateRequest request);

    HoldingImportConfirmationResponse confirm(Long importId);

    void deleteSnapshot(Long snapshotId);
}
