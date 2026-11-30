package com.personalfinancehub.account.application;

import com.personalfinancehub.account.api.CreateAccountRequest;
import com.personalfinancehub.account.api.UpdateAccountRequest;
import com.personalfinancehub.account.domain.InvestmentAccount;
import com.personalfinancehub.account.domain.InvestmentAccountRepository;
import com.personalfinancehub.common.error.ConflictException;
import com.personalfinancehub.common.error.NotFoundException;
import com.personalfinancehub.common.money.CurrencyCode;
import com.personalfinancehub.platform.application.PlatformService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvestmentAccountService {

    private final InvestmentAccountRepository accountRepository;
    private final PlatformService platformService;

    public InvestmentAccountService(
            InvestmentAccountRepository accountRepository, PlatformService platformService) {
        this.accountRepository = accountRepository;
        this.platformService = platformService;
    }

    @Transactional(readOnly = true)
    public List<InvestmentAccount> listByUser(UUID userId) {
        return accountRepository.findAllByUserIdOrderByNameAsc(userId);
    }

    @Transactional(readOnly = true)
    public InvestmentAccount getOwnedAccount(UUID userId, UUID accountId) {
        return accountRepository
                .findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new NotFoundException("Investment account not found"));
    }

    @Transactional
    public InvestmentAccount create(UUID userId, CreateAccountRequest request) {
        platformService.getOwnedPlatform(userId, request.platformId());
        String trimmedName = request.name().trim();
        if (accountRepository.existsByUserIdAndPlatformIdAndNameIgnoreCase(userId, request.platformId(), trimmedName)) {
            throw new ConflictException("Account '" + trimmedName + "' already exists on this platform");
        }
        String normalizedCurrency = new CurrencyCode(request.nativeCurrency()).value();
        InvestmentAccount account = new InvestmentAccount(
                userId,
                request.platformId(),
                trimmedName,
                normalizedCurrency,
                request.historyIncomplete(),
                request.notes() != null ? request.notes().trim() : null);
        return accountRepository.save(account);
    }

    @Transactional
    public InvestmentAccount update(UUID userId, UUID accountId, UpdateAccountRequest request) {
        InvestmentAccount account = getOwnedAccount(userId, accountId);
        String trimmedName = request.name() != null ? request.name().trim() : null;
        String trimmedNotes = request.notes() != null ? request.notes().trim() : null;
        account.update(trimmedName, request.status(), request.historyIncomplete(), trimmedNotes);
        return accountRepository.save(account);
    }

    @Transactional
    public void markHistoryIncomplete(UUID userId, UUID accountId) {
        InvestmentAccount account = getOwnedAccount(userId, accountId);
        if (!account.isHistoryIncomplete()) {
            account.markHistoryIncomplete();
            accountRepository.save(account);
        }
    }
}
