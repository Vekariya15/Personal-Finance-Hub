package com.personalfinancehub.bank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.personalfinancehub.bank.domain.BankAccountType;
import com.personalfinancehub.bank.dto.BankStatementPreviewResponse;
import com.personalfinancehub.bank.dto.BankStatementImportRequest;
import com.personalfinancehub.bank.dto.BankStatementTransactionRequest;
import com.personalfinancehub.bank.entity.BankAccount;
import com.personalfinancehub.bank.repository.BankAccountRepository;
import com.personalfinancehub.bank.service.impl.BankStatementServiceImpl;
import com.personalfinancehub.common.exception.ResourceNotFoundException;
import com.personalfinancehub.entity.FinancialTransaction;
import com.personalfinancehub.enums.FinancialCategory;
import com.personalfinancehub.enums.PaymentMethod;
import com.personalfinancehub.enums.TransactionType;
import com.personalfinancehub.repository.FinancialTransactionRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class BankStatementServiceTests {

    @Test
    void parsesAxisStyleCsvWithPreambleAndQuotedDescriptions() {
        String csv = """
                Account statement
                Name,Private account holder
                Tran Date,CHQNO,PARTICULARS,DR,CR,BAL,SOL
                02-10-2026,,"UPI, Grocery shop",125.50,,874.50,001
                03-10-2026,,Salary,,5000.00,5874.50,001
                04-10-2026,,Interest,-,25.00,5899.50,001
                """;
        BankStatementServiceImpl service = new BankStatementServiceImpl(
                mock(BankAccountRepository.class),
                mock(FinancialTransactionRepository.class));
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "statement.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        BankStatementPreviewResponse response = service.preview(file);

        assertEquals(3, response.rows().size());
        assertEquals("UPI, Grocery shop", response.rows().get(0).description());
        assertEquals(TransactionType.EXPENSE, response.rows().get(0).transactionType());
        assertEquals(FinancialCategory.OTHER_EXPENSE, response.rows().get(0).category());
        assertEquals(0, response.rows().get(0).validationErrors().size());
        assertEquals(TransactionType.INCOME, response.rows().get(1).transactionType());
        assertTrue(response.rows().get(1).validationErrors().isEmpty());
        assertEquals(FinancialCategory.OTHER_INCOME, response.rows().get(1).category());
        assertEquals(TransactionType.INCOME, response.rows().get(2).transactionType());
        assertEquals(FinancialCategory.OTHER_INCOME, response.rows().get(2).category());
        assertTrue(response.rows().get(2).validationErrors().isEmpty());
    }

    @Test
    void marksRowsWithBothDebitAndCreditAsInvalid() {
        String csv = """
                Tran Date,Particulars,DR,CR
                02-10-2026,Transfer,100,200
                """;
        BankStatementServiceImpl service = new BankStatementServiceImpl(
                mock(BankAccountRepository.class),
                mock(FinancialTransactionRepository.class));
        MockMultipartFile file = new MockMultipartFile(
                "file", "statement.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        BankStatementPreviewResponse response = service.preview(file);

        assertEquals(1, response.rows().size());
        assertTrue(response.rows().get(0).validationErrors()
                .contains("Enter an amount in either debit or credit, but not both."));
    }

    @Test
    void treatsZeroInTheUnusedColumnAsEmpty() {
        String csv = """
                Tran Date,Particulars,DR,CR
                02-10-2026,Salary credit,0.00,"75,000.00"
                03-10-2026,Card payment,"1,250.00",0.00
                04-10-2026,Balance line,0.00,0.00
                """;
        BankStatementServiceImpl service = new BankStatementServiceImpl(
                mock(BankAccountRepository.class),
                mock(FinancialTransactionRepository.class));
        MockMultipartFile file = new MockMultipartFile(
                "file", "statement.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        BankStatementPreviewResponse response = service.preview(file);

        assertEquals(TransactionType.INCOME, response.rows().get(0).transactionType());
        assertEquals(0, new BigDecimal("75000.00").compareTo(response.rows().get(0).amount()));
        assertTrue(response.rows().get(0).validationErrors().isEmpty());
        assertEquals(TransactionType.EXPENSE, response.rows().get(1).transactionType());
        assertEquals(0, new BigDecimal("1250.00").compareTo(response.rows().get(1).amount()));
        assertTrue(response.rows().get(1).validationErrors().isEmpty());
        assertTrue(!response.rows().get(2).validationErrors().isEmpty());
    }

    @Test
    void importsCreditWithAnIncomeCategory() {
        BankAccountRepository accounts = mock(BankAccountRepository.class);
        FinancialTransactionRepository transactions = mock(FinancialTransactionRepository.class);
        when(accounts.findById(7L)).thenReturn(Optional.of(new BankAccount(
                "Example Bank",
                "Salary",
                "1234",
                BankAccountType.BANK,
                BigDecimal.ZERO,
                null,
                null)));
        BankStatementServiceImpl service = new BankStatementServiceImpl(accounts, transactions);

        service.importTransactions(new BankStatementImportRequest(7L, List.of(
                new BankStatementTransactionRequest(
                        LocalDate.of(2026, 10, 3),
                        "Salary",
                        new BigDecimal("5000.00"),
                        TransactionType.INCOME,
                        FinancialCategory.OTHER_INCOME))));

        ArgumentCaptor<FinancialTransaction> captor =
                ArgumentCaptor.forClass(FinancialTransaction.class);
        verify(transactions).save(captor.capture());
        assertEquals(TransactionType.INCOME, captor.getValue().getTransactionType());
        assertEquals(FinancialCategory.OTHER_INCOME, captor.getValue().getCategory());
        assertEquals(PaymentMethod.BANK_TRANSFER, captor.getValue().getPaymentMethod());
    }

    @Test
    void missingBankAccountIsReportedAsNotFound() {
        BankAccountRepository accounts = mock(BankAccountRepository.class);
        when(accounts.findById(7L)).thenReturn(Optional.empty());
        BankStatementServiceImpl service = new BankStatementServiceImpl(
                accounts, mock(FinancialTransactionRepository.class));

        org.junit.jupiter.api.Assertions.assertThrows(
                ResourceNotFoundException.class,
                () -> service.importTransactions(new BankStatementImportRequest(
                        7L,
                        List.of(new BankStatementTransactionRequest(
                                LocalDate.of(2026, 10, 3),
                                "Salary",
                                new BigDecimal("5000.00"),
                                TransactionType.INCOME,
                                FinancialCategory.OTHER_INCOME)))));
    }
}
