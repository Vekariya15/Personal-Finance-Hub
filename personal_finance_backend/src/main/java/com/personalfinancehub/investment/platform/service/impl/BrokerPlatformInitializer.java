package com.personalfinancehub.investment.platform.service.impl;

import com.personalfinancehub.investment.platform.domain.BrokerCode;
import com.personalfinancehub.investment.platform.entity.BrokerPlatform;
import com.personalfinancehub.investment.platform.repository.BrokerPlatformRepository;
import java.util.List;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ensures the supported broker choices exist in an existing database.
 */
@Component
public class BrokerPlatformInitializer {



    private final BrokerPlatformRepository platformRepository;

    public BrokerPlatformInitializer(BrokerPlatformRepository platformRepository) {
        this.platformRepository = platformRepository;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedSupportedPlatforms() {
        List<BrokerPlatform> seedPlatforms = List.of(
                new BrokerPlatform(BrokerCode.ZERODHA, "Zerodha"),
                new BrokerPlatform(BrokerCode.KOTAK_NEO, "Kotak Neo"),
                new BrokerPlatform(BrokerCode.INDMONEY, "INDmoney"),
                new BrokerPlatform(BrokerCode.OTHER, "Other"));

        int created = 0;
        for (BrokerPlatform seed : seedPlatforms) {
            var existing = platformRepository.findByCode(seed.getCode());
            if (existing.isEmpty()) {
                platformRepository.save(seed);
                created++;
            } else if (!existing.get().isActive()) {
                existing.get().activate();
            }
        }
        if (created > 0) {
        }
    }
}
