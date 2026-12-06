package com.personalfinancehub.investment.holding.repository;

import com.personalfinancehub.investment.holding.entity.InvestmentHolding;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for positions stored in a holdings snapshot.
 */
public interface InvestmentHoldingRepository extends JpaRepository<InvestmentHolding, Long> {

    List<InvestmentHolding> findAllBySnapshot_IdInOrderByAsset_SymbolAsc(
            Collection<Long> snapshotIds);

    List<InvestmentHolding> findAllBySnapshot_IdOrderByAsset_SymbolAsc(Long snapshotId);

    void deleteAllBySnapshot_Id(Long snapshotId);

    Optional<InvestmentHolding> findById(Long id);
}
