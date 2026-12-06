package com.personalfinancehub.investment.platform.service;

import com.personalfinancehub.investment.platform.dto.BrokerPlatformResponse;
import java.util.List;

/**
 * Investment brokerage platform operations.
 */
public interface BrokerPlatformService {

    List<BrokerPlatformResponse> getPlatforms();
}
