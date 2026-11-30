package com.personalfinancehub.account.api;

import com.personalfinancehub.account.domain.AccountStatus;
import com.personalfinancehub.account.domain.InvestmentAccount;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        UUID platformId,
        String name,
        String nativeCurrency,
        AccountStatus status,
        boolean historyIncomplete,
        String notes,
        Instant createdAt,
        Instant updatedAt) {

    public static AccountResponse from(InvestmentAccount account) {
        return new AccountResponse(
                account.getId(),
                account.getPlatformId(),
                account.getName(),
                account.getNativeCurrency(),
                account.getStatus(),
                account.isHistoryIncomplete(),
                account.getNotes(),
                account.getCreatedAt(),
                account.getUpdatedAt());
    }
}
