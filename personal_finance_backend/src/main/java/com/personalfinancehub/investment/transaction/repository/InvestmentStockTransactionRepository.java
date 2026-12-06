package com.personalfinancehub.investment.transaction.repository;

import com.personalfinancehub.investment.transaction.entity.InvestmentStockTransaction;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestmentStockTransactionRepository
        extends JpaRepository<InvestmentStockTransaction, Long> {

    List<InvestmentStockTransaction> findAllByAccount_IdAndAsset_IdOrderByTransactionDateAscIdAsc(
            Long accountId,
            Long assetId);

    List<InvestmentStockTransaction> findAllByAccount_IdIn(Collection<Long> accountIds);
}
