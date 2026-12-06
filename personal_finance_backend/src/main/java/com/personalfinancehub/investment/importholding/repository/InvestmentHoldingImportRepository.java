package com.personalfinancehub.investment.importholding.repository;

import com.personalfinancehub.investment.importholding.entity.InvestmentHoldingImport;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for staged holdings imports.
 */
public interface InvestmentHoldingImportRepository
        extends JpaRepository<InvestmentHoldingImport, Long> {

    Optional<InvestmentHoldingImport> findByIdAndAccount_ActiveTrue(Long id);

    List<InvestmentHoldingImport> findAllBySnapshot_Id(Long snapshotId);
}
