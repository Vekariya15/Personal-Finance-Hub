package com.personalfinancehub.investment.platform.controller;

import com.personalfinancehub.investment.platform.dto.BrokerPlatformResponse;
import com.personalfinancehub.investment.platform.service.BrokerPlatformService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for supported investment brokers.
 */
@RestController
@RequestMapping("/api/v1/investments/platforms")
public class BrokerPlatformController {

    private final BrokerPlatformService platformService;

    public BrokerPlatformController(BrokerPlatformService platformService) {
        this.platformService = platformService;
    }

    @GetMapping
    public ResponseEntity<List<BrokerPlatformResponse>> getPlatforms() {
        return ResponseEntity.ok(platformService.getPlatforms());
    }
}
