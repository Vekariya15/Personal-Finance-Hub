package com.personalfinancehub.investment.importholding.service.impl;

import com.personalfinancehub.investment.account.entity.InvestmentAccount;
import com.personalfinancehub.investment.account.repository.InvestmentAccountRepository;
import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.investment.asset.domain.InvestmentMarket;
import com.personalfinancehub.investment.asset.entity.InvestmentAsset;
import com.personalfinancehub.investment.asset.repository.InvestmentAssetRepository;
import com.personalfinancehub.investment.holding.entity.InvestmentHolding;
import com.personalfinancehub.investment.holding.entity.InvestmentHoldingSnapshot;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingRepository;
import com.personalfinancehub.investment.holding.repository.InvestmentHoldingSnapshotRepository;
import com.personalfinancehub.investment.importholding.domain.ImportStatus;
import com.personalfinancehub.investment.importholding.dto.HoldingImportConfirmationResponse;
import com.personalfinancehub.investment.importholding.dto.HoldingImportPreviewResponse;
import com.personalfinancehub.investment.importholding.dto.HoldingImportRowResponse;
import com.personalfinancehub.investment.importholding.dto.HoldingImportRowUpdateRequest;
import com.personalfinancehub.investment.importholding.entity.InvestmentHoldingImport;
import com.personalfinancehub.investment.importholding.entity.InvestmentHoldingImportRow;
import com.personalfinancehub.investment.importholding.parser.HoldingsStatementParser;
import com.personalfinancehub.investment.importholding.parser.HoldingsStatementParserRegistry;
import com.personalfinancehub.investment.importholding.parser.ParsedHoldingRow;
import com.personalfinancehub.investment.importholding.parser.ParsedHoldingsWorkbook;
import com.personalfinancehub.investment.importholding.repository.InvestmentHoldingImportRepository;
import com.personalfinancehub.investment.importholding.repository.InvestmentHoldingImportRowRepository;
import com.personalfinancehub.investment.importholding.service.HoldingsImportService;
import com.personalfinancehub.investment.platform.domain.BrokerCode;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Parses broker files into persistent previews and confirmed dated snapshots.
 */
@Service
@Transactional(readOnly = true)
public class HoldingsImportServiceImpl implements HoldingsImportService {

    private static final Logger logger =
            LoggerFactory.getLogger(HoldingsImportServiceImpl.class);
    private static final long MAX_FILE_SIZE_BYTES = 15L * 1024 * 1024;

    private final InvestmentAccountRepository accountRepository;
    private final InvestmentAssetRepository assetRepository;
    private final InvestmentHoldingSnapshotRepository snapshotRepository;
    private final InvestmentHoldingRepository holdingRepository;
    private final InvestmentHoldingImportRepository importRepository;
    private final InvestmentHoldingImportRowRepository importRowRepository;
    private final HoldingsStatementParserRegistry parserRegistry;

    public HoldingsImportServiceImpl(
            InvestmentAccountRepository accountRepository,
            InvestmentAssetRepository assetRepository,
            InvestmentHoldingSnapshotRepository snapshotRepository,
            InvestmentHoldingRepository holdingRepository,
            InvestmentHoldingImportRepository importRepository,
            InvestmentHoldingImportRowRepository importRowRepository,
            HoldingsStatementParserRegistry parserRegistry) {
        this.accountRepository = accountRepository;
        this.assetRepository = assetRepository;
        this.snapshotRepository = snapshotRepository;
        this.holdingRepository = holdingRepository;
        this.importRepository = importRepository;
        this.importRowRepository = importRowRepository;
        this.parserRegistry = parserRegistry;
    }

    @Override
    @Transactional
    public HoldingImportPreviewResponse preview(
            Long accountId,
            LocalDate snapshotDate,
            MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Select a holdings file to upload.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Holdings files must be 15 MB or smaller.");
        }
        InvestmentAccount account = accountRepository.findByIdAndActiveTrue(accountId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Active investment account not found: " + accountId));
        String fileName = safeFileName(file.getOriginalFilename());
        validateFileExtension(fileName);
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "Could not read the uploaded holdings file.", exception);
        }
        String fingerprint = fingerprint(content);
        if (snapshotRepository.existsByAccount_IdAndFileFingerprint(accountId, fingerprint)) {
            throw new IllegalArgumentException(
                    "This exact holdings file has already been imported for this account.");
        }

        BrokerCode brokerCode = account.getPlatform().getCode();
        HoldingsStatementParser parser = parserRegistry.forBroker(brokerCode);
        ParsedHoldingsWorkbook parsed = parser.parse(fileName, content);
        LocalDate asOfDate = snapshotDate == null ? LocalDate.now() : snapshotDate;
        List<ParsedHoldingRow> validatedRows = parsed.rows().stream()
                .map(this::validateExistingAsset)
                .toList();
        int validCount = (int) validatedRows.stream()
                .filter(ParsedHoldingRow::isValid)
                .count();
        InvestmentHoldingImport stagedImport = importRepository.save(
                new InvestmentHoldingImport(
                        account,
                        fileName,
                        fingerprint,
                        brokerCode,
                        asOfDate,
                        parsed.headerRowNumber(),
                        validatedRows.size(),
                        validCount,
                        validatedRows.size() - validCount));
        List<InvestmentHoldingImportRow> stagedRows = validatedRows.stream()
                .map(row -> toEntity(stagedImport, row))
                .toList();
        importRowRepository.saveAll(stagedRows);
        logger.info(
                "Staged holdings import id={} accountId={} rows={} errors={}",
                stagedImport.getId(),
                accountId,
                validatedRows.size(),
                validatedRows.size() - validCount);
        return toResponse(stagedImport, stagedRows);
    }

    @Override
    @Transactional
    public HoldingImportPreviewResponse getPreview(Long importId) {
        InvestmentHoldingImport stagedImport = findImport(importId);
        List<InvestmentHoldingImportRow> rows =
                importRowRepository.findAllByInvestmentImport_IdOrderBySourceRowNumberAsc(
                        importId);
        if (stagedImport.getStatus() == ImportStatus.PREVIEW) {
            revalidateImportRows(stagedImport, rows);
        }
        return toResponse(stagedImport, rows);
    }

    @Override
    @Transactional
    public HoldingImportPreviewResponse updatePreviewRow(
            Long importId,
            Long rowId,
            HoldingImportRowUpdateRequest request) {
        InvestmentHoldingImport stagedImport = findImport(importId);
        if (stagedImport.getStatus() != ImportStatus.PREVIEW) {
            throw new IllegalArgumentException(
                    "Confirmed imports cannot be edited. Remove the snapshot and upload again.");
        }
        InvestmentHoldingImportRow row = importRowRepository
                .findByIdAndInvestmentImport_Id(rowId, importId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Import row not found: " + rowId));

        String symbol = request.symbol().trim().toUpperCase(Locale.ROOT);
        String exchange = request.exchange().trim().toUpperCase(Locale.ROOT);
        String market = request.market().name();
        String currency = request.market() == InvestmentMarket.INDIA ? "INR" : "USD";
        String assetName = request.assetName() == null || request.assetName().isBlank()
                ? symbol
                : truncate(request.assetName().trim(), 180);
        List<String> errors = new java.util.ArrayList<>();

        boolean indiaExchange = "NSE".equals(exchange) || "BSE".equals(exchange);
        boolean usExchange = "NASDAQ".equals(exchange) || "NYSE".equals(exchange);
        if ((request.market() == InvestmentMarket.INDIA && !indiaExchange)
                || (request.market() == InvestmentMarket.US && !usExchange)) {
            errors.add("Exchange must match the selected India or US market.");
        }
        InvestmentAsset existingAsset = assetRepository
                .findBySymbolIgnoreCaseAndExchangeIgnoreCase(symbol, exchange)
                .orElse(null);
        if (existingAsset != null
                && (existingAsset.getMarket() != request.market()
                || !existingAsset.getCurrencyCode().equals(currency))) {
            errors.add("Existing asset has different market or currency data.");
        }
        List<InvestmentHoldingImportRow> allRows =
                importRowRepository.findAllByInvestmentImport_IdOrderBySourceRowNumberAsc(
                        importId);
        boolean duplicate = allRows.stream()
                .filter(other -> !other.getId().equals(rowId))
                .anyMatch(other -> symbol.equalsIgnoreCase(other.getSymbol())
                        && exchange.equalsIgnoreCase(other.getExchange()));
        if (duplicate) {
            errors.add("This stock and exchange already appears in another row.");
        }
        BigDecimal investedAmount = request.investedAmount();
        if (investedAmount == null && request.averagePrice() != null) {
            investedAmount = request.quantity()
                    .multiply(request.averagePrice())
                    .setScale(2, java.math.RoundingMode.HALF_UP);
        }
        row.update(
                symbol,
                assetName,
                exchange,
                market,
                request.quantity(),
                request.averagePrice(),
                roundCurrencyAmount(investedAmount),
                roundCurrencyAmount(request.marketValue()),
                currency,
                String.join("\n", errors));
        importRowRepository.save(row);
        allRows = importRowRepository
                .findAllByInvestmentImport_IdOrderBySourceRowNumberAsc(importId);
        revalidateImportRows(stagedImport, allRows);
        return toResponse(stagedImport, allRows);
    }

    @Override
    @Transactional
    public HoldingImportConfirmationResponse confirm(Long importId) {
        InvestmentHoldingImport stagedImport = findImport(importId);
        if (stagedImport.getStatus() != ImportStatus.PREVIEW) {
            throw new IllegalArgumentException("This holdings preview was already confirmed.");
        }
        if (snapshotRepository.existsByAccount_IdAndFileFingerprint(
                stagedImport.getAccount().getId(),
                stagedImport.getFileFingerprint())) {
            throw new IllegalArgumentException(
                    "This exact holdings file has already been imported for this account.");
        }
        List<InvestmentHoldingImportRow> previewRows =
                importRowRepository.findAllByInvestmentImport_IdOrderBySourceRowNumberAsc(
                        importId);
        revalidateImportRows(stagedImport, previewRows);
        List<InvestmentHoldingImportRow> validRows =
                importRowRepository
                        .findAllByInvestmentImport_IdAndValidTrueOrderBySourceRowNumberAsc(
                                importId);
        if (validRows.isEmpty()) {
            throw new IllegalArgumentException(
                    "There are no valid holdings rows to import.");
        }

        InvestmentHoldingSnapshot snapshot = snapshotRepository.saveAndFlush(
                new InvestmentHoldingSnapshot(
                        stagedImport.getAccount(),
                        stagedImport.getSnapshotDate(),
                        stagedImport.getFileName(),
                        stagedImport.getFileFingerprint()));
        List<InvestmentHolding> holdings = validRows.stream()
                .map(row -> toHolding(snapshot, row))
                .toList();
        holdingRepository.saveAll(holdings);
        stagedImport.confirm(snapshot);
        importRepository.save(stagedImport);
        logger.info(
                "Confirmed holdings import id={} snapshotId={} positions={} skipped={}",
                importId,
                snapshot.getId(),
                holdings.size(),
                stagedImport.getErrorRows());
        return new HoldingImportConfirmationResponse(
                importId,
                snapshot.getId(),
                stagedImport.getAccount().getId(),
                stagedImport.getAccount().getAccountName(),
                snapshot.getSnapshotDate(),
                holdings.size(),
                stagedImport.getErrorRows());
    }

    @Override
    @Transactional
    public void deleteSnapshot(Long snapshotId) {
        InvestmentHoldingSnapshot snapshot = snapshotRepository.findById(snapshotId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Holdings snapshot not found: " + snapshotId));

        List<InvestmentHoldingImport> imports =
                importRepository.findAllBySnapshot_Id(snapshotId);
        for (InvestmentHoldingImport stagedImport : imports) {
            importRowRepository.deleteAllByInvestmentImport_Id(stagedImport.getId());
        }
        importRepository.deleteAll(imports);
        holdingRepository.deleteAllBySnapshot_Id(snapshotId);
        snapshotRepository.delete(snapshot);
        logger.info(
                "Deleted holdings snapshot id={} accountId={} imports={}",
                snapshotId,
                snapshot.getAccount().getId(),
                imports.size());
    }

    private InvestmentHoldingImport findImport(Long importId) {
        return importRepository.findByIdAndAccount_ActiveTrue(importId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Holdings import preview not found: " + importId));
    }

    private InvestmentHoldingImportRow toEntity(
            InvestmentHoldingImport stagedImport,
            ParsedHoldingRow row) {
        return new InvestmentHoldingImportRow(
                stagedImport,
                row.sourceRowNumber(),
                row.symbol(),
                truncate(row.assetName(), 180),
                row.exchange(),
                row.market(),
                row.quantity(),
                row.averagePrice(),
                row.investedAmount(),
                row.marketValue(),
                row.currencyCode(),
                String.join("\n", row.errors()),
                row.isValid());
    }

    private void revalidateCurrencyAmounts(List<InvestmentHoldingImportRow> rows) {
        for (InvestmentHoldingImportRow row : rows) {
            List<String> errors = row.getValidationErrors() == null
                    || row.getValidationErrors().isBlank()
                    ? new java.util.ArrayList<>()
                    : new java.util.ArrayList<>(row.getValidationErrors().lines().toList());
            errors.removeIf(error ->
                    "Invested amount exceeds supported precision.".equals(error)
                            && fitsCurrencyPrecision(row.getInvestedAmount()));
            errors.removeIf(error ->
                    "Market value exceeds supported precision.".equals(error)
                            && fitsCurrencyPrecision(row.getMarketValue()));
            if (errors.size() != (row.getValidationErrors() == null
                    || row.getValidationErrors().isBlank()
                    ? 0
                    : row.getValidationErrors().lines().count())) {
                row.replaceValidationErrors(String.join("\n", errors));
            }
        }
    }

    private void revalidateImportRows(
            InvestmentHoldingImport stagedImport,
            List<InvestmentHoldingImportRow> rows) {
        revalidateCurrencyAmounts(rows);
        int validCount = (int) rows.stream()
                .filter(InvestmentHoldingImportRow::isValid)
                .count();
        stagedImport.updateValidationCounts(validCount, rows.size() - validCount);
        importRepository.save(stagedImport);
    }

    private boolean fitsCurrencyPrecision(BigDecimal amount) {
        if (amount == null) {
            return true;
        }
        BigDecimal rounded = roundCurrencyAmount(amount);
        return rounded.precision() - rounded.scale() <= 18;
    }

    private BigDecimal roundCurrencyAmount(BigDecimal amount) {
        return amount == null
                ? null
                : amount.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private ParsedHoldingRow validateExistingAsset(ParsedHoldingRow row) {
        if (row.symbol() == null || row.exchange() == null) {
            return row;
        }
        InvestmentAsset existing = assetRepository
                .findBySymbolIgnoreCaseAndExchangeIgnoreCase(
                        row.symbol(), row.exchange())
                .orElse(null);
        if (existing == null) {
            return row;
        }
        List<String> errors = new java.util.ArrayList<>(row.errors());
        if (!existing.getMarket().name().equals(row.market())
                || !existing.getCurrencyCode().equals(row.currencyCode())) {
            errors.add("Existing asset has different market or currency data.");
        }
        return new ParsedHoldingRow(
                row.sourceRowNumber(),
                row.symbol(),
                row.assetName(),
                row.exchange(),
                row.market(),
                row.quantity(),
                row.averagePrice(),
                row.investedAmount(),
                row.marketValue(),
                row.currencyCode(),
                List.copyOf(errors));
    }

    private InvestmentHolding toHolding(
            InvestmentHoldingSnapshot snapshot,
            InvestmentHoldingImportRow row) {
        InvestmentMarket market = InvestmentMarket.valueOf(row.getMarket());
        String symbol = row.getSymbol().toUpperCase(Locale.ROOT);
        String exchange = row.getExchange().toUpperCase(Locale.ROOT);
        InvestmentAsset asset = assetRepository
                .findBySymbolIgnoreCaseAndExchangeIgnoreCase(symbol, exchange)
                .orElseGet(() -> assetRepository.save(new InvestmentAsset(
                        symbol,
                        row.getAssetName(),
                        exchange,
                        market,
                        row.getCurrencyCode())));
        if (asset.getMarket() != market
                || !asset.getCurrencyCode().equals(row.getCurrencyCode())) {
            throw new IllegalArgumentException(
                    "Existing asset " + symbol + " has conflicting market or currency data.");
        }
        return new InvestmentHolding(
                snapshot,
                asset,
                row.getQuantity(),
                row.getAveragePrice(),
                row.getInvestedAmount(),
                row.getMarketValue(),
                row.getCurrencyCode(),
                row.getSourceRowNumber());
    }

    private HoldingImportPreviewResponse toResponse(
            InvestmentHoldingImport stagedImport,
            List<InvestmentHoldingImportRow> rows) {
        InvestmentAccount account = stagedImport.getAccount();
        List<HoldingImportRowResponse> rowResponses = rows.stream()
                .map(row -> new HoldingImportRowResponse(
                        row.getId(),
                        row.getSourceRowNumber(),
                        row.getSymbol(),
                        row.getAssetName(),
                        row.getExchange(),
                        row.getMarket(),
                        row.getQuantity(),
                        row.getAveragePrice(),
                        row.getInvestedAmount(),
                        row.getMarketValue(),
                        row.getCurrencyCode(),
                        row.isValid(),
                        row.getValidationErrors() == null
                                || row.getValidationErrors().isBlank()
                                ? List.of()
                                : row.getValidationErrors().lines().toList()))
                .toList();
        return new HoldingImportPreviewResponse(
                stagedImport.getId(),
                account.getId(),
                account.getAccountName(),
                stagedImport.getParserCode(),
                account.getOtherBrokerName() == null
                        ? account.getPlatform().getDisplayName()
                        : account.getOtherBrokerName(),
                stagedImport.getFileName(),
                stagedImport.getSnapshotDate(),
                stagedImport.getHeaderRowNumber(),
                stagedImport.getTotalRows(),
                stagedImport.getValidRows(),
                stagedImport.getErrorRows(),
                stagedImport.getStatus(),
                rowResponses);
    }

    private String safeFileName(String originalFileName) {
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new IllegalArgumentException("The uploaded file must have a name.");
        }
        String portable = originalFileName.replace('\\', '/');
        String name = Path.of(portable).getFileName().toString().trim();
        if (name.isBlank() || name.length() > 255) {
            throw new IllegalArgumentException(
                    "The uploaded file name must be between 1 and 255 characters.");
        }
        return name;
    }

    private void validateFileExtension(String fileName) {
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".csv")
                && !lowerName.endsWith(".xls")
                && !lowerName.endsWith(".xlsx")) {
            throw new IllegalArgumentException(
                    "Use a CSV, XLS, or XLSX holdings file.");
        }
    }

    private String fingerprint(byte[] content) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private String truncate(String value, int maximumLength) {
        if (value == null || value.length() <= maximumLength) {
            return value;
        }
        return value.substring(0, maximumLength);
    }
}
