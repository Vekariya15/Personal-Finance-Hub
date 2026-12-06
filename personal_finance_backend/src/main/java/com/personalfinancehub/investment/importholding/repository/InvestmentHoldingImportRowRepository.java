package com.personalfinancehub.investment.importholding.repository;

import com.personalfinancehub.investment.importholding.entity.InvestmentHoldingImportRow;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for parsed rows staged for review.
 */
public interface InvestmentHoldingImportRowRepository
        extends JpaRepository<InvestmentHoldingImportRow, Long> {

    List<InvestmentHoldingImportRow> findAllByInvestmentImport_IdOrderBySourceRowNumberAsc(
            Long importId);

    List<InvestmentHoldingImportRow> findAllByInvestmentImport_IdAndValidTrueOrderBySourceRowNumberAsc(
            Long importId);

    java.util.Optional<InvestmentHoldingImportRow> findByIdAndInvestmentImport_Id(
            Long rowId,
            Long importId);

    void deleteAllByInvestmentImport_Id(Long importId);
}
