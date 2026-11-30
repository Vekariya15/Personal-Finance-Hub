package com.personalfinancehub.account.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvestmentAccountRepository extends JpaRepository<InvestmentAccount, UUID> {

    List<InvestmentAccount> findAllByUserIdOrderByNameAsc(UUID userId);

    Optional<InvestmentAccount> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserIdAndPlatformIdAndNameIgnoreCase(UUID userId, UUID platformId, String name);
}
