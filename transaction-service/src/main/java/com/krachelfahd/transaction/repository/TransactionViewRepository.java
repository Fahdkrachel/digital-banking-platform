package com.krachelfahd.transaction.repository;

import com.krachelfahd.transaction.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;

public interface TransactionViewRepository extends JpaRepository<TransactionView, String> {
    List<TransactionView> findByAccountId(String accountId);
    List<TransactionView> findByStatusAndCreatedAtBefore(TransactionStatus status, Instant cutoff);
}
