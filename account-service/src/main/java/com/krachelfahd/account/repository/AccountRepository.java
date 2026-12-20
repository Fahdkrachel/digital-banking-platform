package com.krachelfahd.account.repository;

import com.krachelfahd.account.model.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<BankAccount, String> {
    boolean existsByIban(String iban);
    java.util.List<BankAccount> findByCustomerId(Long customerId);
}
