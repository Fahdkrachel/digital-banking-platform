package com.krachelfahd.transaction.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuditRepository extends JpaRepository<AuditEntry,String> {
    List<AuditEntry> findByTransactionIdOrderByOccurredAtAsc(String transactionId);
}
