package com.personalfinancehub.investment.holding.service.impl;

import com.personalfinancehub.investment.account.entity.InvestmentAccount;
import com.personalfinancehub.investment.account.repository.InvestmentAccountRepository;
import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.domain.InvestmentAssetType;
import com.personalfinancehub.investment.asset.entity.InvestmentAsset;
import com.personalfinancehub.investment.asset.repository.InvestmentAssetRepository;
import com.personalfinancehub.investment.holding.dto.HoldingResponse;
import com.personalfinancehub.investment.holding.dto.HoldingSnapshotResponse;
import com.personalfinancehub.investment.holding.dto.InvestmentDashboardResponse;
import com.personalfinancehub.investment.holding.dto.ManualHoldingRequest;
import com.personalfinancehub.investment.holding.dto.ManualHoldingsRequest;
import com.personalfinancehub.investment.holding.dto.PortfolioCurrencySummary;
import com.personalfinancehub.investment.holding.dto.PortfolioHistoryPoint;
import com.personalfinancehub.investment.holding.entity.InvestmentHolding;
import com.personalfinancehub.investment.holding.entity.InvestmentHoldingSnapshot;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingRepository;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingSnapshotRepository;
import com.personalfinancehub.investment.holding.service.InvestmentHoldingService;
import com.personalfinancehub.investment.price.domain.QuoteKey;
import com.personalfinancehub.investment.price.domain.QuoteResult;
import com.personalfinancehub.investment.price.service.MarketPriceService;
import com.personalfinancehub.investment.transaction.domain.StockTransactionType;
import com.personalfinancehub.investment.transaction.entity.InvestmentStockTransaction;
import com.personalfinancehub.investment.transaction.repository.InvestmentStockTransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds holdings views from the latest imported snapshot per account.
 */
@Service
@Transactional(readOnly = true)
public class InvestmentHoldingServiceImpl implements InvestmentHoldingService {

    private final InvestmentAccountRepository accountRepository;
    private final InvestmentAssetRepository assetRepository;
    private final InvestmentHoldingSnapshotRepository snapshotRepository;
    private final InvestmentHoldingRepository holdingRepository;
    private final InvestmentStockTransactionRepository transactionRepository;
    private final MarketPriceService marketPriceService;

    public InvestmentHoldingServiceImpl(
            InvestmentAccountRepository accountRepository,
            InvestmentAssetRepository assetRepository,
            InvestmentHoldingSnapshotRepository snapshotRepository,
            InvestmentHoldingRepository holdingRepository,
            InvestmentStockTransactionRepository transactionRepository,
            MarketPriceService marketPriceService) {
        this.accountRepository = accountRepository;
        this.assetRepository = assetRepository;
        this.snapshotRepository = snapshotRepository;
        this.holdingRepository = holdingRepository;
        this.transactionRepository = transactionRepository;
        this.marketPriceService = marketPriceService;
    }

    @Override
    public InvestmentDashboardResponse getDashboard(String platformCode, Long accountId) {
        List<InvestmentAccount> accounts = accountRepository
                .findAllByActiveTrueOrderByAccountNameAsc()
                .stream()
                .filter(account -> accountId == null || account.getId().equals(accountId))
                .filter(account -> platformCode == null || platformCode.isBlank()
                        || account.getPlatform().getCode().name()
                        .equalsIgnoreCase(platformCode.trim()))
                .toList();

        if (accountId != null && accounts.isEmpty()) {
            throw new ResourceNotFoundException(
                    "Active investment account not found: " + accountId);
        }
        if (accounts.isEmpty()) {
            return new InvestmentDashboardResponse(0, 0, List.of(), List.of());
        }

        Collection<Long> accountIds = accounts.stream()
                .map(InvestmentAccount::getId)
                .toList();
        List<InvestmentHoldingSnapshot> snapshots =
                snapshotRepository
                        .findAllByAccount_IdInOrderBySnapshotDateDescImportedAtDescIdDesc(
                                accountIds);
        Map<Long, InvestmentHoldingSnapshot> latestSnapshots = new LinkedHashMap<>();
        for (InvestmentHoldingSnapshot snapshot : snapshots) {
            latestSnapshots.putIfAbsent(snapshot.getAccount().getId(), snapshot);
        }
        if (latestSnapshots.isEmpty()) {
            return new InvestmentDashboardResponse(accounts.size(), 0, List.of(), List.of());
        }

        List<InvestmentHolding> positions = holdingRepository
                .findAllBySnapshot_IdInOrderByAsset_SymbolAsc(
                        latestSnapshots.values().stream()
                                .map(InvestmentHoldingSnapshot::getId)
                                .toList());
        Map<HoldingKey, TransactionTotals> transactionTotals = new LinkedHashMap<>();
        transactionRepository.findAllByAccount_IdIn(accountIds).forEach(transaction -> {
            HoldingKey key = new HoldingKey(
                    transaction.getAccount().getId(),
                    transaction.getAsset().getId());
            transactionTotals.computeIfAbsent(key, ignored -> new TransactionTotals())
                    .add(transaction);
        });
        List<HoldingResponse> responsePositions = positions.stream()
                .map(position -> toHoldingResponse(
                        position,
                        transactionTotals.getOrDefault(
                                new HoldingKey(
                                        position.getSnapshot().getAccount().getId(),
                                        position.getAsset().getId()),
                                new TransactionTotals())))
                .toList();
        Map<String, CurrencyTotals> totals = new LinkedHashMap<>();
        positions.forEach(position ->
                totals.computeIfAbsent(
                                position.getCurrencyCode(),
                                ignored -> new CurrencyTotals())
                        .add(position));
        List<PortfolioCurrencySummary> summaries = totals.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getValue().toResponse(entry.getKey()))
                .toList();
        return new InvestmentDashboardResponse(
                accounts.size(),
                responsePositions.size(),
                summaries,
                responsePositions);
    }

    @Override
    public InvestmentDashboardResponse refreshMarketValues(String platformCode, Long accountId) {
        InvestmentDashboardResponse dashboard = getDashboard(platformCode, accountId);
        List<QuoteKey> keys = dashboard.holdings().stream()
                .filter(this::isListedStock)
                .map(this::quoteKey)
                .distinct()
                .toList();
        // One failing symbol must not fail the whole refresh: each holding carries its own status.
        Map<QuoteKey, QuoteResult> quotes = keys.isEmpty()
                ? Map.of()
                : marketPriceService.getQuotes(keys);
        List<HoldingResponse> refreshedPositions = dashboard.holdings().stream()
                .map(holding -> {
                    if (!isListedStock(holding)) {
                        return holding;
                    }
                    QuoteResult result = quotes.get(quoteKey(holding));
                    if (result == null || !result.hasQuote()) {
                        return holding.withPriceUnavailable(result == null
                                ? "No price was returned for " + holding.symbol() + "."
                                : result.message());
                    }
                    return holding.withQuote(result.quote(), result.status(), result.message());
                })
                .toList();

        Map<String, RefreshedCurrencyTotals> totals = new TreeMap<>();
        refreshedPositions.forEach(holding -> totals
                .computeIfAbsent(holding.currencyCode(), ignored -> new RefreshedCurrencyTotals())
                .add(holding));
        List<PortfolioCurrencySummary> summaries = totals.entrySet().stream()
                .map(entry -> entry.getValue().toResponse(entry.getKey()))
                .toList();
        return new InvestmentDashboardResponse(
                dashboard.accountCount(),
                dashboard.positionCount(),
                summaries,
                refreshedPositions);
    }

    @Override
    public List<PortfolioHistoryPoint> getPortfolioHistory(
            java.time.LocalDate fromDate, java.time.LocalDate toDate) {
        if (fromDate == null || toDate == null) {
            throw new IllegalArgumentException("Both fromDate and toDate are required.");
        }
        if (fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("From date cannot be after to date");
        }
        List<Long> accountIds = accountRepository.findAllByActiveTrueOrderByAccountNameAsc()
                .stream().map(InvestmentAccount::getId).toList();
        if (accountIds.isEmpty()) {
            return List.of();
        }
        // Newest first, so the first match per account is its latest snapshot on a date.
        List<InvestmentHoldingSnapshot> snapshots = snapshotRepository
                .findAllByAccount_IdInOrderBySnapshotDateDescImportedAtDescIdDesc(accountIds);
        if (snapshots.isEmpty()) {
            return List.of();
        }
        Map<Long, List<InvestmentHolding>> holdingsBySnapshot = new java.util.HashMap<>();
        holdingRepository.findAllBySnapshot_IdInOrderByAsset_SymbolAsc(
                        snapshots.stream().map(InvestmentHoldingSnapshot::getId).toList())
                .forEach(holding -> holdingsBySnapshot
                        .computeIfAbsent(holding.getSnapshot().getId(), ignored -> new ArrayList<>())
                        .add(holding));

        List<java.time.LocalDate> pointDates = new ArrayList<>();
        for (java.time.YearMonth month = java.time.YearMonth.from(fromDate);
                !month.isAfter(java.time.YearMonth.from(toDate));
                month = month.plusMonths(1)) {
            java.time.LocalDate end = month.atEndOfMonth();
            pointDates.add(end.isAfter(toDate) ? toDate : end);
        }

        List<PortfolioHistoryPoint> points = new ArrayList<>();
        for (java.time.LocalDate pointDate : pointDates) {
            Map<Long, InvestmentHoldingSnapshot> latestByAccount = new LinkedHashMap<>();
            for (InvestmentHoldingSnapshot snapshot : snapshots) {
                if (!snapshot.getSnapshotDate().isAfter(pointDate)) {
                    latestByAccount.putIfAbsent(snapshot.getAccount().getId(), snapshot);
                }
            }
            Map<String, CurrencyTotals> totals = new TreeMap<>();
            Map<String, Integer> counts = new TreeMap<>();
            latestByAccount.values().forEach(snapshot -> holdingsBySnapshot
                    .getOrDefault(snapshot.getId(), List.of())
                    .forEach(holding -> {
                        totals.computeIfAbsent(holding.getCurrencyCode(), ignored -> new CurrencyTotals())
                                .add(holding);
                        counts.merge(holding.getCurrencyCode(), 1, Integer::sum);
                    }));
            totals.forEach((currency, total) -> {
                PortfolioCurrencySummary summary = total.toResponse(currency);
                points.add(new PortfolioHistoryPoint(
                        pointDate,
                        currency,
                        summary.investedAmount(),
                        summary.marketValue(),
                        counts.get(currency),
                        (int) summary.positionsWithMarketValue()));
            });
        }
        return points;
    }

    @Override
    public List<HoldingSnapshotResponse> getSnapshots(Long accountId) {
        List<InvestmentHoldingSnapshot> snapshots;
        if (accountId != null) {
            if (accountRepository.findByIdAndActiveTrue(accountId).isEmpty()) {
                throw new ResourceNotFoundException(
                        "Active investment account not found: " + accountId);
            }
            snapshots = snapshotRepository
                    .findAllByAccount_IdOrderBySnapshotDateDescImportedAtDescIdDesc(
                            accountId);
        } else {
            List<InvestmentAccount> accounts =
                    accountRepository.findAllByActiveTrueOrderByAccountNameAsc();
            if (accounts.isEmpty()) {
                return List.of();
            }
            snapshots = snapshotRepository
                    .findAllByAccount_IdInOrderBySnapshotDateDescImportedAtDescIdDesc(
                            accounts.stream().map(InvestmentAccount::getId).toList());
        }
        List<Long> snapshotIds = snapshots.stream()
                .map(InvestmentHoldingSnapshot::getId)
                .toList();
        Map<Long, Integer> positionCounts = new LinkedHashMap<>();
        if (!snapshotIds.isEmpty()) {
            holdingRepository.findAllBySnapshot_IdInOrderByAsset_SymbolAsc(snapshotIds)
                    .forEach(holding -> positionCounts.merge(
                            holding.getSnapshot().getId(), 1, Integer::sum));
        }
        return snapshots.stream()
                .map(snapshot -> toSnapshotResponse(
                        snapshot,
                        positionCounts.getOrDefault(snapshot.getId(), 0)))
                .toList();
    }

    @Override
    public List<HoldingResponse> getSnapshotHoldings(Long snapshotId) {
        InvestmentHoldingSnapshot snapshot = snapshotRepository.findById(snapshotId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Holdings snapshot not found: " + snapshotId));
        return holdingRepository.findAllBySnapshot_IdOrderByAsset_SymbolAsc(snapshot.getId())
                .stream()
                .map(this::toHoldingResponse)
                .toList();
    }

    @Override
    @Transactional
    public HoldingSnapshotResponse addManualHoldings(
            Long accountId,
            ManualHoldingsRequest request) {
        InvestmentAccount account = findActiveAccount(accountId);
        InvestmentHoldingSnapshot latest = snapshotRepository
                .findFirstByAccount_IdOrderBySnapshotDateDescImportedAtDescIdDesc(accountId)
                .orElse(null);
        List<InvestmentHolding> current = latest == null
                ? List.of()
                : holdingRepository.findAllBySnapshot_IdOrderByAsset_SymbolAsc(latest.getId());

        Set<String> symbols = new HashSet<>();
        for (InvestmentHolding holding : current) {
            symbols.add(assetKey(holding.getAsset().getSymbol(), holding.getAsset().getExchange()));
        }
        List<PositionData> additions = request.holdings().stream()
                .map(this::toPositionData)
                .toList();
        for (PositionData addition : additions) {
            String key = assetKey(addition.asset().getSymbol(), addition.asset().getExchange());
            if (!symbols.add(key)) {
                throw new IllegalArgumentException(
                        "This account already has " + addition.asset().getSymbol()
                                + " on " + addition.asset().getExchange()
                                + ". Edit its existing holding instead.");
            }
        }

        return createManualSnapshot(account, current, null, null, additions);
    }

    @Override
    @Transactional
    public HoldingSnapshotResponse updateHolding(Long holdingId, ManualHoldingRequest request) {
        InvestmentHolding holding = holdingRepository.findById(holdingId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Investment holding not found: " + holdingId));
        InvestmentAccount account = holding.getSnapshot().getAccount();
        InvestmentHoldingSnapshot latest = findLatestSnapshot(account.getId());
        if (!latest.getId().equals(holding.getSnapshot().getId())) {
            throw new IllegalArgumentException(
                    "Only holdings in the latest snapshot can be edited. Add a new snapshot first.");
        }
        PositionData replacement = toPositionData(request);
        List<InvestmentHolding> current =
                holdingRepository.findAllBySnapshot_IdOrderByAsset_SymbolAsc(latest.getId());
        String replacementKey = assetKey(
                replacement.asset().getSymbol(), replacement.asset().getExchange());
        boolean duplicate = current.stream()
                .filter(existing -> !existing.getId().equals(holdingId))
                .anyMatch(existing -> assetKey(
                        existing.getAsset().getSymbol(),
                        existing.getAsset().getExchange()).equals(replacementKey));
        if (duplicate) {
            throw new IllegalArgumentException(
                    "This account already has " + replacement.asset().getSymbol()
                            + " on " + replacement.asset().getExchange() + ".");
        }
        return createManualSnapshot(account, current, holdingId, replacement, List.of());
    }

    @Override
    @Transactional
    public void deleteHolding(Long holdingId) {
        InvestmentHolding holding = holdingRepository.findById(holdingId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Investment holding not found: " + holdingId));
        InvestmentAccount account = holding.getSnapshot().getAccount();
        InvestmentHoldingSnapshot latest = findLatestSnapshot(account.getId());
        if (!latest.getId().equals(holding.getSnapshot().getId())) {
            throw new IllegalArgumentException(
                    "Only holdings in the latest snapshot can be removed.");
        }
        createManualSnapshot(
                account,
                holdingRepository.findAllBySnapshot_IdOrderByAsset_SymbolAsc(latest.getId()),
                holdingId,
                null,
                List.of());
    }

    private HoldingSnapshotResponse createManualSnapshot(
            InvestmentAccount account,
            List<InvestmentHolding> current,
            Long excludedHoldingId,
            PositionData replacement,
            List<PositionData> additions) {
        InvestmentHoldingSnapshot snapshot = snapshotRepository.saveAndFlush(
                new InvestmentHoldingSnapshot(
                        account,
                        java.time.LocalDate.now(),
                        "Manual update",
                        UUID.randomUUID().toString().replace("-", "")));
        List<InvestmentHolding> newHoldings = current.stream()
                .filter(holding -> excludedHoldingId == null
                        || !holding.getId().equals(excludedHoldingId))
                .map(holding -> new InvestmentHolding(
                        snapshot,
                        holding.getAsset(),
                        holding.getQuantity(),
                        holding.getAveragePrice(),
                        holding.getInvestedAmount(),
                        holding.getMarketValue(),
                        holding.getCurrencyCode(),
                        holding.getSourceRowNumber()))
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        if (replacement != null) {
            newHoldings.add(toHolding(snapshot, replacement));
        }
        additions.stream()
                .map(position -> toHolding(snapshot, position))
                .forEach(newHoldings::add);
        holdingRepository.saveAll(newHoldings);
        return toSnapshotResponse(snapshot, newHoldings.size());
    }

    private InvestmentHolding toHolding(
            InvestmentHoldingSnapshot snapshot,
            PositionData position) {
        return new InvestmentHolding(
                snapshot,
                position.asset(),
                position.quantity(),
                position.averagePrice(),
                position.investedAmount(),
                position.marketValue(),
                position.currencyCode(),
                0);
    }

    private PositionData toPositionData(ManualHoldingRequest request) {
        String symbol = request.symbol().trim().toUpperCase(Locale.ROOT);
        String exchange = request.exchange().trim().toUpperCase(Locale.ROOT);
        InvestmentMarket market = request.market();
        InvestmentAssetType assetType = request.assetType() == null
                ? (market == InvestmentMarket.INDIA
                        ? InvestmentAssetType.INDIAN_STOCK
                        : InvestmentAssetType.US_STOCK)
                : request.assetType();
        boolean validInstrument = switch (assetType) {
            case INDIAN_STOCK -> market == InvestmentMarket.INDIA
                    && ("NSE".equals(exchange) || "BSE".equals(exchange));
            case MUTUAL_FUND -> market == InvestmentMarket.INDIA
                    && "MUTUAL_FUND".equals(exchange);
            case US_STOCK -> market == InvestmentMarket.US
                    && ("NASDAQ".equals(exchange) || "NYSE".equals(exchange));
            case CRYPTO -> market == InvestmentMarket.US && "CRYPTO".equals(exchange);
            case BOND -> "BOND".equals(exchange);
        };
        if (!validInstrument) {
            throw new IllegalArgumentException(
                    "Asset class, market, and exchange must match.");
        }
        String currency = market == InvestmentMarket.INDIA ? "INR" : "USD";
        String assetName = request.assetName() == null || request.assetName().isBlank()
                ? symbol
                : request.assetName().trim();
        InvestmentAsset asset = assetRepository
                .findBySymbolIgnoreCaseAndExchangeIgnoreCase(symbol, exchange)
                .orElseGet(() -> assetRepository.save(new InvestmentAsset(
                        symbol, assetName, exchange, market, currency, assetType)));
        if (asset.getMarket() != market || asset.getAssetType() != assetType
                || !asset.getCurrencyCode().equals(currency)) {
            throw new IllegalArgumentException(
                    "Existing asset " + symbol + " has conflicting class, market, or currency data.");
        }
        BigDecimal invested = request.investedAmount();
        if (invested == null && request.averagePrice() != null) {
            invested = request.quantity()
                    .multiply(request.averagePrice())
                    .setScale(2, RoundingMode.HALF_UP);
        }
        return new PositionData(
                asset,
                request.quantity(),
                request.averagePrice(),
                invested,
                request.marketValue(),
                currency);
    }

    private InvestmentAccount findActiveAccount(Long accountId) {
        return accountRepository.findByIdAndActiveTrue(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Active investment account not found: " + accountId));
    }

    private InvestmentHoldingSnapshot findLatestSnapshot(Long accountId) {
        return snapshotRepository
                .findFirstByAccount_IdOrderBySnapshotDateDescImportedAtDescIdDesc(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No holdings snapshot exists for this account."));
    }

    private String assetKey(String symbol, String exchange) {
        return symbol.toUpperCase(Locale.ROOT) + "|" + exchange.toUpperCase(Locale.ROOT);
    }

    private boolean isListedStock(HoldingResponse holding) {
        return (holding.assetType() == InvestmentAssetType.INDIAN_STOCK
                || holding.assetType() == InvestmentAssetType.US_STOCK)
                && holding.market() != null
                && holding.exchange() != null && !holding.exchange().isBlank()
                && holding.symbol() != null && !holding.symbol().isBlank();
    }

    private QuoteKey quoteKey(HoldingResponse holding) {
        return new QuoteKey(holding.market(), holding.exchange(), holding.symbol());
    }

    private HoldingResponse toHoldingResponse(InvestmentHolding holding) {
        InvestmentHoldingSnapshot snapshot = holding.getSnapshot();
        InvestmentAccount account = snapshot.getAccount();
        return HoldingResponse.fromSnapshot(
                holding.getId(),
                holding.getAsset().getId(),
                holding.getAsset().getSymbol(),
                holding.getAsset().getAssetName(),
                holding.getAsset().getExchange(),
                holding.getAsset().getMarket(),
                holding.getAsset().getAssetType(),
                holding.getQuantity(),
                holding.getAveragePrice(),
                holding.getInvestedAmount(),
                holding.getMarketValue(),
                holding.getCurrencyCode(),
                account.getId(),
                account.getAccountName(),
                account.getPlatform().getCode(),
                account.getPlatform().getDisplayName(),
                account.getOtherBrokerName(),
                snapshot.getSnapshotDate(),
                null,
                null,
                0);
    }

    private HoldingResponse toHoldingResponse(
            InvestmentHolding holding,
            TransactionTotals transactionTotals) {
        return toHoldingResponse(holding).withTransactions(
                transactionTotals.netQuantity,
                holding.getQuantity().compareTo(transactionTotals.netQuantity) == 0,
                transactionTotals.count);
    }

    private HoldingSnapshotResponse toSnapshotResponse(
            InvestmentHoldingSnapshot snapshot,
            int positionCount) {
        InvestmentAccount account = snapshot.getAccount();
        return new HoldingSnapshotResponse(
                snapshot.getId(),
                account.getId(),
                account.getAccountName(),
                account.getPlatform().getCode(),
                account.getPlatform().getDisplayName(),
                snapshot.getSnapshotDate(),
                snapshot.getImportedAt(),
                snapshot.getFileName(),
                positionCount);
    }

    private static final class CurrencyTotals {
        private BigDecimal invested = BigDecimal.ZERO;
        private BigDecimal marketValue = BigDecimal.ZERO;
        private long investedCount;
        private long marketValueCount;

        private void add(InvestmentHolding holding) {
            if (holding.getInvestedAmount() != null) {
                invested = invested.add(holding.getInvestedAmount());
                investedCount++;
            }
            if (holding.getMarketValue() != null) {
                marketValue = marketValue.add(holding.getMarketValue());
                marketValueCount++;
            }
        }

        private PortfolioCurrencySummary toResponse(String currencyCode) {
            return new PortfolioCurrencySummary(
                    currencyCode,
                    investedCount == 0 ? null : invested,
                    marketValueCount == 0 ? null : marketValue,
                    investedCount,
                    marketValueCount);
        }
    }

    private record PositionData(
            InvestmentAsset asset,
            BigDecimal quantity,
            BigDecimal averagePrice,
            BigDecimal investedAmount,
            BigDecimal marketValue,
            String currencyCode) {
    }

    private record HoldingKey(Long accountId, Long assetId) {
    }

    private static final class TransactionTotals {
        private BigDecimal netQuantity = BigDecimal.ZERO;
        private long count;

        private void add(InvestmentStockTransaction transaction) {
            BigDecimal signedQuantity = transaction.getType() == StockTransactionType.BUY
                    ? transaction.getQuantity()
                    : transaction.getQuantity().negate();
            netQuantity = netQuantity.add(signedQuantity);
            count++;
        }
    }

    private static final class RefreshedCurrencyTotals {
        private BigDecimal invested = BigDecimal.ZERO;
        private BigDecimal marketValue = BigDecimal.ZERO;
        private long investedCount;
        private long marketValueCount;

        private void add(HoldingResponse holding) {
            if (holding.investedAmount() != null) {
                invested = invested.add(holding.investedAmount());
                investedCount++;
            }
            if (holding.marketValue() != null) {
                marketValue = marketValue.add(holding.marketValue());
                marketValueCount++;
            }
        }

        private PortfolioCurrencySummary toResponse(String currencyCode) {
            return new PortfolioCurrencySummary(
                    currencyCode,
                    investedCount == 0 ? null : invested,
                    marketValueCount == 0 ? null : marketValue,
                    investedCount,
                    marketValueCount);
        }
    }
}
