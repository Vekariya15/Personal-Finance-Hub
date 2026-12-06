package com.personalfinancehub.investment.account.repository;

import com.personalfinancehub.investment.account.entity.InvestmentAccount;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for investment accounts.
 */
public interface InvestmentAccountRepository extends JpaRepository<InvestmentAccount, Long> {

    List<InvestmentAccount> findAllByActiveTrueOrderByAccountNameAsc();

    List<InvestmentAccount> findAllByPlatform_CodeAndActiveTrueOrderByAccountNameAsc(
            BrokerCode platformCode);

    Optional<InvestmentAccount> findByIdAndActiveTrue(Long id);
}
