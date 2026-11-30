package com.personalfinancehub.account.api;

import com.personalfinancehub.account.domain.AccountStatus;
import jakarta.validation.constraints.Size;

public record UpdateAccountRequest(
        @Size(min = 1, max = 120) String name,
        AccountStatus status,
        Boolean historyIncomplete,
        @Size(max = 1000) String notes) {}
