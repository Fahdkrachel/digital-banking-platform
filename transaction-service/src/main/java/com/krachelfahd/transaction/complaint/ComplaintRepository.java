package com.krachelfahd.transaction.complaint;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ComplaintRepository extends JpaRepository<Complaint,String> {
    boolean existsByTransactionId(String transactionId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Complaint c where c.id=:id")
    Optional<Complaint> findForUpdate(@Param("id") String id);
}
