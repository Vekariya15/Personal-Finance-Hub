package com.personalfinancehub.bank.repository;

import com.personalfinancehub.bank.entity.BankLedgerEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankLedgerEntryRepository extends JpaRepository<BankLedgerEntry, Long> {

    List<BankLedgerEntry> findAllByBankAccount_IdOrderByTransactionDateDescIdDesc(
            Long bankAccountId);

    List<BankLedgerEntry> findAllByBankAccount_IdOrderByTransactionDateAscIdAsc(
            Long bankAccountId);
}
