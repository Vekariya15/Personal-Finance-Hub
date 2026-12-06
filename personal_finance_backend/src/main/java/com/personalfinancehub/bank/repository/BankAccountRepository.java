package com.personalfinancehub.bank.repository;

import com.personalfinancehub.bank.entity.BankAccount;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {

    List<BankAccount> findAllByOrderByBankNameAscAccountNameAsc();

    boolean existsByBankNameIgnoreCaseAndAccountNameIgnoreCaseAndLastFourDigits(
            String bankName, String accountName, String lastFourDigits);
}
