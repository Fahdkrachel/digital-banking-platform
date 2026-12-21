package com.krachelfahd.notification.repository;

import com.krachelfahd.notification.model.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;

public interface NotificationRepository extends JpaRepository<Notification,String> {
    List<Notification> findTop50ByStatusOrderByCreatedAtAsc(NotificationStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notification n where n.id = :id")
    Optional<Notification> findForUpdate(@Param("id") String id);
}
