package com.personalfinancehub.investment.platform.service.impl;

import com.personalfinancehub.investment.platform.dto.BrokerPlatformResponse;
import com.personalfinancehub.investment.platform.repository.BrokerPlatformRepository;
import com.personalfinancehub.investment.platform.service.BrokerPlatformService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements brokerage platform lookup.
 */
@Service
@Transactional(readOnly = true)
public class BrokerPlatformServiceImpl implements BrokerPlatformService {

    private final BrokerPlatformRepository platformRepository;

    public BrokerPlatformServiceImpl(BrokerPlatformRepository platformRepository) {
        this.platformRepository = platformRepository;
    }

    @Override
    public List<BrokerPlatformResponse> getPlatforms() {
        return platformRepository.findAllByActiveTrueOrderByIdAsc().stream()
                .map(platform -> new BrokerPlatformResponse(
                        platform.getId(),
                        platform.getCode(),
                        platform.getDisplayName()))
                .toList();
    }
}
