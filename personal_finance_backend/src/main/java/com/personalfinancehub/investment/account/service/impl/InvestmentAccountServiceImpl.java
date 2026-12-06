package com.personalfinancehub.investment.account.service.impl;

import com.personalfinancehub.investment.account.dto.InvestmentAccountRequest;
import com.personalfinancehub.investment.account.dto.InvestmentAccountResponse;
import com.personalfinancehub.investment.account.entity.InvestmentAccount;
import com.personalfinancehub.investment.account.repository.InvestmentAccountRepository;
import com.personalfinancehub.investment.account.service.InvestmentAccountService;
import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
import com.personalfinancehub.investment.platform.entity.BrokerPlatform;
import com.personalfinancehub.investment.platform.repository.BrokerPlatformRepository;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements validation and persistence for brokerage accounts.
 */
@Service
@Transactional(readOnly = true)
public class InvestmentAccountServiceImpl implements InvestmentAccountService {

    private static final Logger logger =
            LoggerFactory.getLogger(InvestmentAccountServiceImpl.class);

    private final InvestmentAccountRepository accountRepository;
    private final BrokerPlatformRepository platformRepository;

    public InvestmentAccountServiceImpl(
            InvestmentAccountRepository accountRepository,
            BrokerPlatformRepository platformRepository) {
        this.accountRepository = accountRepository;
        this.platformRepository = platformRepository;
    }

    @Override
    public List<InvestmentAccountResponse> getAccounts(String platformCode) {
        List<InvestmentAccount> accounts;
        if (platformCode == null || platformCode.isBlank()) {
            accounts = accountRepository.findAllByActiveTrueOrderByAccountNameAsc();
        } else {
            BrokerCode code = parseCode(platformCode);
            accounts = accountRepository
                    .findAllByPlatform_CodeAndActiveTrueOrderByAccountNameAsc(code);
        }
        return accounts.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public InvestmentAccountResponse createAccount(InvestmentAccountRequest request) {
        BrokerPlatform platform = findPlatform(request.platformCode());
        String otherBroker = validateOtherBroker(platform.getCode(), request.otherBrokerName());
        InvestmentAccount account = new InvestmentAccount(
                platform,
                request.accountName().trim(),
                otherBroker);
        InvestmentAccount saved = accountRepository.save(account);
        logger.info("Created investment account id={} platform={}",
                saved.getId(), platform.getCode());
        return toResponse(saved);
    }

    @Override
    @Transactional
    public InvestmentAccountResponse updateAccount(
            Long id,
            InvestmentAccountRequest request) {
        InvestmentAccount account = findAccount(id);
        BrokerPlatform platform = findPlatform(request.platformCode());
        String otherBroker = validateOtherBroker(platform.getCode(), request.otherBrokerName());
        account.update(platform, request.accountName().trim(), otherBroker);
        InvestmentAccount saved = accountRepository.save(account);
        logger.info("Updated investment account id={}", id);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void deactivateAccount(Long id) {
        InvestmentAccount account = findAccount(id);
        account.deactivate();
        logger.info("Deactivated investment account id={}", id);
    }

    private InvestmentAccount findAccount(Long id) {
        return accountRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Active investment account not found: " + id));
    }

    private BrokerPlatform findPlatform(String rawCode) {
        BrokerCode code = parseCode(rawCode);
        return platformRepository.findByCodeAndActiveTrue(code)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Unsupported brokerage platform: " + code));
    }

    private BrokerCode parseCode(String rawCode) {
        try {
            return BrokerCode.valueOf(rawCode.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new IllegalArgumentException(
                    "Unsupported brokerage platform: " + rawCode);
        }
    }

    private String validateOtherBroker(BrokerCode code, String otherBrokerName) {
        if (code == BrokerCode.OTHER) {
            if (otherBrokerName == null || otherBrokerName.isBlank()) {
                throw new IllegalArgumentException(
                        "Broker name is required when the platform is Other");
            }
            return otherBrokerName.trim();
        }
        if (otherBrokerName != null && !otherBrokerName.isBlank()) {
            throw new IllegalArgumentException(
                    "A custom broker name is only allowed for the Other platform");
        }
        return null;
    }

    private InvestmentAccountResponse toResponse(InvestmentAccount account) {
        return new InvestmentAccountResponse(
                account.getId(),
                account.getPlatform().getCode(),
                account.getPlatform().getDisplayName(),
                account.getAccountName(),
                account.getOtherBrokerName(),
                account.isActive());
    }
}
