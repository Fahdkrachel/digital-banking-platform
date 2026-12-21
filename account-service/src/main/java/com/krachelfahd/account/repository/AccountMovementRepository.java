package com.krachelfahd.account.repository;

import com.krachelfahd.account.model.AccountMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface AccountMovementRepository extends JpaRepository<AccountMovement,String> {
    List<AccountMovement> findByAccountIdAndBusinessDate(String accountId, LocalDate date);
    List<AccountMovement> findByAccountIdAndCreatedAtAfter(String accountId, java.time.Instant after);
}
