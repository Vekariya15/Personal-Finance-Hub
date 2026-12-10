package com.personalfinancehub.bank.service.impl;

import com.personalfinancehub.bank.domain.BankAccountType;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.bank.domain.BankLedgerEntryType;
import com.personalfinancehub.bank.dto.BankAccountRequest;
import com.personalfinancehub.bank.dto.BankAccountResponse;
import com.personalfinancehub.bank.dto.BankLedgerEntryRequest;
import com.personalfinancehub.bank.dto.BankLedgerEntryResponse;
import com.personalfinancehub.bank.entity.BankAccount;
import com.personalfinancehub.bank.entity.BankLedgerEntry;
import com.personalfinancehub.bank.repository.BankAccountRepository;
import com.personalfinancehub.bank.repository.BankLedgerEntryRepository;
import com.personalfinancehub.bank.service.BankAccountService;
import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.dto.FinancialTransactionResponse;
import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.repository.FinancialTransactionRepository;
import java.util.List;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BankAccountServiceImpl implements BankAccountService {

    private final BankAccountRepository repository;
    private final FinancialTransactionRepository transactionRepository;
    private final BankLedgerEntryRepository ledgerRepository;

    public BankAccountServiceImpl(
            BankAccountRepository repository,
            FinancialTransactionRepository transactionRepository,
            BankLedgerEntryRepository ledgerRepository) {
        this.repository = repository;
        this.transactionRepository = transactionRepository;
        this.ledgerRepository = ledgerRepository;
    }

    @Override
    public List<BankAccountResponse> getAccounts() {
        return repository.findAllByOrderByBankNameAscAccountNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public BankAccountResponse createAccount(BankAccountRequest request) {
        String bankName = request.bankName().trim();
        String accountName = request.accountName().trim();
        BankAccountType accountType = request.accountType();
        String lastFourDigits = request.lastFourDigits() == null
                ? ""
                : request.lastFourDigits().trim();
        if (accountType != BankAccountType.CASH && !lastFourDigits.matches("\\d{4}")) {
            throw new IllegalArgumentException(
                    "Enter the last four account digits for a bank account or fixed deposit.");
        }
        if (accountType == BankAccountType.CASH) {
            lastFourDigits = null;
        }
        String normalizedLastFourDigits = lastFourDigits;
        if (accountType == BankAccountType.FIXED_DEPOSIT
                && (request.annualInterestRate() == null || request.maturityDate() == null)) {
            throw new IllegalArgumentException(
                    "Fixed deposits need an annual interest rate and maturity date.");
        }
        if (request.annualInterestRate() != null
                && request.annualInterestRate().compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Annual interest rate cannot exceed 100%.");
        }
        if (repository.findAllByOrderByBankNameAscAccountNameAsc().stream().anyMatch(existing ->
                existing.getBankName().equalsIgnoreCase(bankName)
                        && existing.getAccountName().equalsIgnoreCase(accountName)
                        && java.util.Objects.equals(
                                existing.getLastFourDigits(), normalizedLastFourDigits))) {
            throw new IllegalArgumentException("This bank account is already saved.");
        }
        return toResponse(repository.save(new BankAccount(
                bankName,
                accountName,
                lastFourDigits,
                accountType,
                request.openingBalance(),
                request.annualInterestRate(),
                request.maturityDate())));
    }

    @Override
    public List<FinancialTransactionResponse> getTransactions(Long accountId) {
        BankAccount account = repository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Bank account not found: " + accountId));
        if (account.getAccountType() != BankAccountType.BANK) {
            return List.of();
        }
        return transactionRepository
                .findAllByAccountNameAndDeletedFalseOrderByTransactionDateDescIdDesc(
                        account.displayName())
                .stream()
                .map(BankAccountServiceImpl::toTransactionResponse)
                .toList();
    }

    @Override
    public List<BankLedgerEntryResponse> getLedgerEntries(Long accountId) {
        BankAccount account = findAccount(accountId);
        requireLedgerAccount(account);
        return buildLedger(account).stream()
                .sorted(java.util.Comparator.comparing(BankLedgerEntryResponse::transactionDate)
                        .thenComparing(BankLedgerEntryResponse::id).reversed())
                .toList();
    }

    @Override
    @Transactional
    public BankLedgerEntryResponse addLedgerEntry(
            Long accountId, BankLedgerEntryRequest request) {
        BankAccount account = findAccount(accountId);
        requireLedgerAccount(account);
        if (request.entryType() == BankLedgerEntryType.INTEREST
                && account.getAccountType() != BankAccountType.FIXED_DEPOSIT) {
            throw new IllegalArgumentException("Interest entries are only available for fixed deposits.");
        }
        if (request.entryType() == BankLedgerEntryType.WITHDRAWAL) {
            requireBalanceCoversWithdrawal(
                    account, request.transactionDate(), request.amount());
        }
        BankLedgerEntry entry = ledgerRepository.save(new BankLedgerEntry(
                account,
                request.entryType(),
                request.transactionDate(),
                request.description().trim(),
                request.amount()));
        List<BankLedgerEntryResponse> updated = buildLedger(account);
        return updated.stream()
                .filter(row -> row.id().equals(entry.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Could not load the saved account ledger entry."));
    }

    private List<BankLedgerEntryResponse> buildLedger(BankAccount account) {
        List<BankLedgerEntryResponse> entries = new ArrayList<>();
        BigDecimal balance = account.getOpeningBalance();
        for (BankLedgerEntry entry : ledgerRepository
                .findAllByBankAccount_IdOrderByTransactionDateAscIdAsc(account.getId())) {
            balance = updateBalance(balance, entry.getEntryType(), entry.getAmount());
            entries.add(new BankLedgerEntryResponse(
                    entry.getId(),
                    entry.getEntryType(),
                    entry.getTransactionDate(),
                    entry.getDescription(),
                    entry.getAmount(),
                    balance));
        }
        return entries;
    }

    private BigDecimal currentBalance(BankAccount account) {
        if (account.getAccountType() == BankAccountType.BANK) {
            String accountName = account.displayName();
            return account.getOpeningBalance()
                    .add(transactionRepository.calculateAccountTotal(
                            TransactionType.INCOME, accountName))
                    .subtract(transactionRepository.calculateAccountTotal(
                            TransactionType.EXPENSE, accountName));
        }
        return ledgerRepository
                .findAllByBankAccount_IdOrderByTransactionDateAscIdAsc(account.getId())
                .stream()
                .reduce(
                        account.getOpeningBalance(),
                        (balance, entry) -> updateBalance(
                                balance, entry.getEntryType(), entry.getAmount()),
                        BigDecimal::add);
    }

    /**
     * Rejects a withdrawal that would overdraw the account on its own date or on any
     * later date. A backdated withdrawal is placed after entries already recorded on
     * the same day, matching the ledger's date-then-id ordering.
     */
    private void requireBalanceCoversWithdrawal(
            BankAccount account, LocalDate transactionDate, BigDecimal amount) {
        BigDecimal balance = account.getOpeningBalance();
        boolean applied = false;
        for (BankLedgerEntry entry : ledgerRepository
                .findAllByBankAccount_IdOrderByTransactionDateAscIdAsc(account.getId())) {
            if (!applied && entry.getTransactionDate().isAfter(transactionDate)) {
                balance = balance.subtract(amount);
                applied = true;
                requireNonNegative(balance);
            }
            balance = updateBalance(balance, entry.getEntryType(), entry.getAmount());
            if (applied) {
                requireNonNegative(balance);
            }
        }
        if (!applied) {
            requireNonNegative(balance.subtract(amount));
        }
    }

    private static void requireNonNegative(BigDecimal balance) {
        if (balance.signum() < 0) {
            throw new IllegalArgumentException(
                    "Withdrawal amount cannot exceed the account balance on that date "
                            + "or make a later balance negative.");
        }
    }

    private BigDecimal updateBalance(
            BigDecimal balance, BankLedgerEntryType type, BigDecimal amount) {
        return switch (type) {
            case DEPOSIT, INTEREST -> balance.add(amount);
            case WITHDRAWAL -> balance.subtract(amount);
        };
    }

    private BankAccount findAccount(Long accountId) {
        return repository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Bank account not found: " + accountId));
    }

    private void requireLedgerAccount(BankAccount account) {
        if (account.getAccountType() == BankAccountType.BANK) {
            throw new IllegalArgumentException(
                    "Manual ledger entries are available for fixed deposits and cash accounts.");
        }
    }

    private BankAccountResponse toResponse(BankAccount account) {
        return new BankAccountResponse(
                account.getId(),
                account.getBankName(),
                account.getAccountName(),
                account.getLastFourDigits(),
                account.displayName(),
                account.getAccountType(),
                account.getOpeningBalance(),
                currentBalance(account),
                account.getAnnualInterestRate(),
                account.getMaturityDate());
    }

    private static FinancialTransactionResponse toTransactionResponse(
            FinancialTransaction transaction) {
        return new FinancialTransactionResponse(
                transaction.getId(),
                transaction.getTransactionType(),
                transaction.getCategory(),
                transaction.getDescription(),
                transaction.getAmount().toPlainString(),
                transaction.getCurrencyCode(),
                transaction.getTransactionDate(),
                transaction.getPaymentMethod(),
                transaction.getAccountName(),
                transaction.getNotes(),
                transaction.getCreatedAt(),
                transaction.getUpdatedAt());
    }
}
