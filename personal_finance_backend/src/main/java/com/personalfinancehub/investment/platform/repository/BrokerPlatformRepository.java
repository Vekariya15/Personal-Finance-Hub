package com.personalfinancehub.investment.platform.repository;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import com.personalfinancehub.investment.platform.entity.BrokerPlatform;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for supported brokerage platforms.
 */
public interface BrokerPlatformRepository extends JpaRepository<BrokerPlatform, Long> {

    Optional<BrokerPlatform> findByCodeAndActiveTrue(BrokerCode code);

    Optional<BrokerPlatform> findByCode(BrokerCode code);

    List<BrokerPlatform> findAllByActiveTrueOrderByIdAsc();
}
