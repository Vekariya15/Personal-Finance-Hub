package com.personalfinancehub.investment.transaction.service.impl;

import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.investment.holding.entity.InvestmentHolding;
import com.personalfinancehub.investment.holding.entity.InvestmentHoldingSnapshot;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingRepository;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingSnapshotRepository;
import com.personalfinancehub.investment.transaction.domain.StockTransactionType;
import com.personalfinancehub.investment.transaction.dto.StockTransactionRequest;
import com.personalfinancehub.investment.transaction.dto.StockTransactionResponse;
import com.personalfinancehub.investment.transaction.dto.StockTransactionsResponse;
import com.personalfinancehub.investment.transaction.entity.InvestmentStockTransaction;
import com.personalfinancehub.investment.transaction.repository.InvestmentStockTransactionRepository;
import com.personalfinancehub.investment.transaction.service.InvestmentStockTransactionService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class InvestmentStockTransactionServiceImpl
        implements InvestmentStockTransactionService {

    private final InvestmentHoldingRepository holdingRepository;
    private final InvestmentHoldingSnapshotRepository snapshotRepository;
    private final InvestmentStockTransactionRepository transactionRepository;

    public InvestmentStockTransactionServiceImpl(
            InvestmentHoldingRepository holdingRepository,
            InvestmentHoldingSnapshotRepository snapshotRepository,
            InvestmentStockTransactionRepository transactionRepository) {
        this.holdingRepository = holdingRepository;
        this.snapshotRepository = snapshotRepository;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public StockTransactionsResponse getTransactions(Long holdingId) {
        return summarize(requireCurrentHolding(holdingId));
    }

    @Override
    @Transactional
    public StockTransactionsResponse addTransaction(
            Long holdingId,
            StockTransactionRequest request) {
        InvestmentHolding holding = requireCurrentHolding(holdingId);
        requirePositionNeverNegative(
                transactionRepository.findAllByAccount_IdAndAsset_IdOrderByTransactionDateAscIdAsc(
                        holding.getSnapshot().getAccount().getId(), holding.getAsset().getId()),
                null,
                new PositionChange(Long.MAX_VALUE, request.transactionDate(),
                        signed(request.type(), request.quantity())));
        transactionRepository.save(new InvestmentStockTransaction(
                holding.getSnapshot().getAccount(),
                holding.getAsset(),
                request.type(),
                request.transactionDate(),
                request.quantity(),
                request.pricePerShare()));
        return summarize(holding);
    }

    @Override
    @Transactional
    public StockTransactionResponse updateTransaction(
            Long transactionId,
            StockTransactionRequest request) {
        InvestmentStockTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Stock transaction not found: " + transactionId));
        requirePositionNeverNegative(
                siblings(transaction),
                transaction.getId(),
                new PositionChange(transaction.getId(), request.transactionDate(),
                        signed(request.type(), request.quantity())));
        transaction.update(
                request.type(),
                request.transactionDate(),
                request.quantity(),
                request.pricePerShare());
        return toResponse(transactionRepository.save(transaction));
    }

    @Override
    @Transactional
    public void deleteTransaction(Long transactionId) {
        InvestmentStockTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Stock transaction not found: " + transactionId));
        requirePositionNeverNegative(siblings(transaction), transaction.getId(), null);
        transactionRepository.delete(transaction);
    }

    private InvestmentHolding requireCurrentHolding(Long holdingId) {
        InvestmentHolding holding = holdingRepository.findById(holdingId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Investment holding not found: " + holdingId));
        InvestmentHoldingSnapshot latest = snapshotRepository
                .findFirstByAccount_IdOrderBySnapshotDateDescImportedAtDescIdDesc(
                        holding.getSnapshot().getAccount().getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No current holdings snapshot exists for this account."));
        if (!latest.getId().equals(holding.getSnapshot().getId())) {
            throw new IllegalArgumentException(
                    "Transactions can only be managed for a holding in the latest snapshot.");
        }
        return holding;
    }

    private StockTransactionsResponse summarize(InvestmentHolding holding) {
        Long accountId = holding.getSnapshot().getAccount().getId();
        Long assetId = holding.getAsset().getId();
        List<InvestmentStockTransaction> transactions =
                transactionRepository
                        .findAllByAccount_IdAndAsset_IdOrderByTransactionDateAscIdAsc(
                                accountId, assetId);
        BigDecimal netQuantity = transactions.stream()
                .map(transaction -> transaction.getType() == StockTransactionType.BUY
                        ? transaction.getQuantity()
                        : transaction.getQuantity().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new StockTransactionsResponse(
                holding.getId(),
                holding.getAsset().getSymbol(),
                holding.getCurrencyCode(),
                holding.getQuantity(),
                netQuantity,
                holding.getQuantity().compareTo(netQuantity) == 0,
                transactions.stream().map(this::toResponse).toList());
    }

    private StockTransactionResponse toResponse(InvestmentStockTransaction transaction) {
        return new StockTransactionResponse(
                transaction.getId(),
                transaction.getType(),
                transaction.getTransactionDate(),
                transaction.getQuantity(),
                transaction.getPricePerShare(),
                transaction.getTotalAmount());
    }

    private List<InvestmentStockTransaction> siblings(InvestmentStockTransaction transaction) {
        return transactionRepository.findAllByAccount_IdAndAsset_IdOrderByTransactionDateAscIdAsc(
                transaction.getAccount().getId(), transaction.getAsset().getId());
    }

    private static BigDecimal signed(StockTransactionType type, BigDecimal quantity) {
        return type == StockTransactionType.BUY ? quantity : quantity.negate();
    }

    /**
     * Replays the trade history in date order, with {@code excludedId} removed and
     * {@code change} applied, and rejects it if shares held ever drop below zero.
     */
    private static void requirePositionNeverNegative(
            List<InvestmentStockTransaction> existing,
            Long excludedId,
            PositionChange change) {
        List<PositionChange> changes = new java.util.ArrayList<>();
        existing.stream()
                .filter(transaction -> !transaction.getId().equals(excludedId))
                .map(transaction -> new PositionChange(
                        transaction.getId(),
                        transaction.getTransactionDate(),
                        signed(transaction.getType(), transaction.getQuantity())))
                .forEach(changes::add);
        if (change != null) {
            changes.add(change);
        }
        changes.sort(java.util.Comparator.comparing(PositionChange::date)
                .thenComparing(PositionChange::order));
        BigDecimal held = BigDecimal.ZERO;
        for (PositionChange item : changes) {
            held = held.add(item.quantity());
            if (held.signum() < 0) {
                throw new IllegalArgumentException(
                        "Sell quantity exceeds the shares held on " + item.date()
                                + ". Record the matching buy first.");
            }
        }
    }

    private record PositionChange(Long order, java.time.LocalDate date, BigDecimal quantity) {
    }
}
