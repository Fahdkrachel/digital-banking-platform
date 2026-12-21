package com.krachelfahd.account.repository;

import com.krachelfahd.account.model.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<BankAccount, String> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from BankAccount a where a.id = :id")
    java.util.Optional<BankAccount> findForUpdate(@org.springframework.data.repository.query.Param("id") String id);
    boolean existsByIban(String iban);
    java.util.List<BankAccount> findByCustomerId(Long customerId);
}
