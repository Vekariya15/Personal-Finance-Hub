package com.personalfinancehub.investment.holding.repository;

import com.personalfinancehub.investment.holding.entity.InvestmentHoldingSnapshot;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for historical holdings snapshots.
 */
public interface InvestmentHoldingSnapshotRepository
        extends JpaRepository<InvestmentHoldingSnapshot, Long> {

    boolean existsByAccount_IdAndFileFingerprint(Long accountId, String fileFingerprint);

    Optional<InvestmentHoldingSnapshot> findByIdAndAccount_Id(Long id, Long accountId);

    Optional<InvestmentHoldingSnapshot>
            findFirstByAccount_IdOrderBySnapshotDateDescImportedAtDescIdDesc(Long accountId);

    List<InvestmentHoldingSnapshot> findAllByAccount_IdOrderBySnapshotDateDescImportedAtDescIdDesc(
            Long accountId);

    List<InvestmentHoldingSnapshot> findAllByAccount_IdInOrderBySnapshotDateDescImportedAtDescIdDesc(
            Collection<Long> accountIds);
}
