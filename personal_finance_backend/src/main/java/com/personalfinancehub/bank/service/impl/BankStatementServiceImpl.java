package com.personalfinancehub.bank.service.impl;

import com.personalfinancehub.bank.dto.BankStatementImportRequest;
import com.personalfinancehub.bank.dto.BankStatementImportResponse;
import com.personalfinancehub.bank.dto.BankStatementPreviewResponse;
import com.personalfinancehub.bank.dto.BankStatementPreviewRow;
import com.personalfinancehub.bank.dto.BankStatementTransactionRequest;
import com.personalfinancehub.bank.domain.BankAccountType;
import com.personalfinancehub.bank.entity.BankAccount;
import com.personalfinancehub.bank.repository.BankAccountRepository;
import com.personalfinancehub.bank.service.BankStatementService;
import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.PaymentMethod;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.repository.FinancialTransactionRepository;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class BankStatementServiceImpl implements BankStatementService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            DateTimeFormatter.ofPattern("d-M-uuuu", Locale.ROOT),
            DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT),
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("d-MMM-uuuu", Locale.ENGLISH));

    private final BankAccountRepository bankAccountRepository;
    private final FinancialTransactionRepository transactionRepository;

    public BankStatementServiceImpl(
            BankAccountRepository bankAccountRepository,
            FinancialTransactionRepository transactionRepository) {
        this.bankAccountRepository = bankAccountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Override
    public BankStatementPreviewResponse preview(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Select a bank statement CSV file.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("Bank statements must be 10 MB or smaller.");
        }
        String fileName = safeFileName(file.getOriginalFilename());
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new IllegalArgumentException("Upload a CSV bank statement.");
        }
        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            if (content.startsWith("\uFEFF")) {
                content = content.substring(1);
            }
            return parse(fileName, content);
        } catch (IOException exception) {
            throw new IllegalArgumentException(
                    "Could not read the uploaded bank statement.", exception);
        }
    }

    @Override
    @Transactional
    public BankStatementImportResponse importTransactions(BankStatementImportRequest request) {
        BankAccount account = bankAccountRepository.findById(request.bankAccountId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Saved bank account not found: " + request.bankAccountId()));
        if (account.getAccountType() != BankAccountType.BANK) {
            throw new IllegalArgumentException(
                    "Bank statements can only be imported to a bank account.");
        }
        String accountName = account.displayName();
        int imported = 0;
        int duplicates = 0;
        for (BankStatementTransactionRequest item : request.transactions()) {
            if (item.category().getTransactionType() != item.transactionType()) {
                throw new IllegalArgumentException(
                        "Each category must match its transaction's credit or debit type.");
            }
            if (transactionRepository
                    .existsByTransactionDateAndAmountAndDescriptionIgnoreCaseAndTransactionTypeAndAccountNameAndDeletedFalse(
                            item.transactionDate(),
                            item.amount(),
                            item.description().trim(),
                            item.transactionType(),
                            accountName)) {
                duplicates++;
                continue;
            }
            FinancialTransaction transaction = new FinancialTransaction();
            transaction.setTransactionType(item.transactionType());
            transaction.setCategory(item.category());
            transaction.setDescription(item.description().trim());
            transaction.setAmount(item.amount());
            transaction.setCurrencyCode("INR");
            transaction.setTransactionDate(item.transactionDate());
            transaction.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
            transaction.setAccountName(accountName);
            transaction.setNotes("Imported from bank statement");
            transactionRepository.save(transaction);
            imported++;
        }
        return new BankStatementImportResponse(imported, duplicates);
    }

    private BankStatementPreviewResponse parse(String fileName, String content) {
        List<List<String>> records = parseCsv(content);
        Header header = null;
        int headerIndex = -1;
        for (int i = 0; i < records.size(); i++) {
            Header candidate = findHeader(records.get(i));
            if (candidate != null) {
                header = candidate;
                headerIndex = i;
                break;
            }
        }
        if (header == null) {
            throw new IllegalArgumentException(
                    "Could not find transaction columns. Include date, description, debit (DR), and credit (CR) headers.");
        }

        List<BankStatementPreviewRow> rows = new ArrayList<>();
        for (int i = headerIndex + 1; i < records.size(); i++) {
            List<String> record = records.get(i);
            String description = valueAt(record, header.description()).trim();
            String debitText = valueAt(record, header.debit()).trim();
            String creditText = valueAt(record, header.credit()).trim();
            boolean debitEntered = !debitText.isEmpty() && !debitText.equals("-");
            boolean creditEntered = !creditText.isEmpty() && !creditText.equals("-");
            if (!debitEntered && !creditEntered) {
                continue;
            }
            String dateText = valueAt(record, header.date()).trim();
            LocalDate date = parseDate(dateText);
            List<String> errors = new ArrayList<>();
            if (date == null) {
                errors.add("Date is missing or uses an unsupported format.");
            }
            BigDecimal debit = parseAmount(debitText, errors, "Debit");
            BigDecimal credit = parseAmount(creditText, errors, "Credit");
            // Many bank exports print 0.00 in the unused column; that is not an amount.
            if (debit != null && credit != null) {
                if (debit.signum() == 0 && credit.signum() != 0) {
                    debit = null;
                } else if (credit.signum() == 0 && debit.signum() != 0) {
                    credit = null;
                }
            }
            if ((debit == null) == (credit == null)) {
                errors.add("Enter an amount in either debit or credit, but not both.");
            }
            BigDecimal amount = debit != null ? debit : credit;
            boolean isDebit = debit != null || (credit == null && debitEntered);
            if (amount != null && amount.signum() <= 0) {
                errors.add("Amount must be greater than zero.");
            }
            if (description.isBlank()) {
                errors.add("Description is required.");
            }
            rows.add(new BankStatementPreviewRow(
                    i + 1,
                    date,
                    description,
                    amount,
                    isDebit ? TransactionType.EXPENSE : TransactionType.INCOME,
                    isDebit ? FinancialCategory.OTHER_EXPENSE
                            : FinancialCategory.OTHER_INCOME,
                    List.copyOf(errors)));
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No dated debit or credit transactions were found.");
        }
        return new BankStatementPreviewResponse(fileName, rows);
    }

    private static Header findHeader(List<String> cells) {
        int date = -1;
        int description = -1;
        int debit = -1;
        int credit = -1;
        for (int i = 0; i < cells.size(); i++) {
            String value = cells.get(i).trim().toLowerCase(Locale.ROOT)
                    .replaceAll("[^a-z]", "");
            if (List.of("trandate", "transactiondate", "date", "valuedate").contains(value)) {
                date = i;
            } else if (List.of("particulars", "description", "narration", "remarks").contains(value)) {
                description = i;
            } else if (List.of("dr", "debit", "withdrawal", "withdrawals").contains(value)) {
                debit = i;
            } else if (List.of("cr", "credit", "deposit", "deposits").contains(value)) {
                credit = i;
            }
        }
        return date >= 0 && description >= 0 && debit >= 0 && credit >= 0
                ? new Header(date, description, debit, credit)
                : null;
    }

    private static List<List<String>> parseCsv(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            if (quoted) {
                if (current == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else if (current == '"') {
                    quoted = false;
                } else {
                    field.append(current);
                }
            } else if (current == '"' && field.isEmpty()) {
                quoted = true;
            } else if (current == ',') {
                record.add(field.toString());
                field.setLength(0);
            } else if (current == '\n' || current == '\r') {
                if (current == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                record.add(field.toString());
                field.setLength(0);
                if (record.stream().anyMatch(cell -> !cell.isBlank())) {
                    records.add(record);
                }
                record = new ArrayList<>();
            } else {
                field.append(current);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("The CSV file contains an unclosed quoted field.");
        }
        if (!record.isEmpty() || !field.isEmpty()) {
            record.add(field.toString());
            if (record.stream().anyMatch(cell -> !cell.isBlank())) {
                records.add(record);
            }
        }
        return records;
    }

    private static BigDecimal parseAmount(
            String value, List<String> errors, String label) {
        if (value.isBlank() || value.equals("-")) {
            return null;
        }
        try {
            return new BigDecimal(value.replace(",", "").replace("₹", "").trim());
        } catch (NumberFormatException exception) {
            errors.add(label + " amount is not a valid number.");
            return null;
        }
    }

    private static LocalDate parseDate(String value) {
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // Try the next supported bank-export date format.
            }
        }
        return null;
    }

    private static String valueAt(List<String> row, int index) {
        return index < row.size() ? row.get(index) : "";
    }

    private static String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "statement.csv";
        }
        String normalized = fileName.replace('\\', '/');
        return normalized.substring(normalized.lastIndexOf('/') + 1);
    }

    private record Header(int date, int description, int debit, int credit) {
    }
}
