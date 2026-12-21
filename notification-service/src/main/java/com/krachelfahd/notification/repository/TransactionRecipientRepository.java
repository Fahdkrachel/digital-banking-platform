package com.krachelfahd.notification.repository;

import com.krachelfahd.notification.model.TransactionRecipient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRecipientRepository extends JpaRepository<TransactionRecipient,String> {}
