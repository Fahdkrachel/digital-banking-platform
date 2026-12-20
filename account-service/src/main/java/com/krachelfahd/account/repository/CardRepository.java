package com.krachelfahd.account.repository;

import com.krachelfahd.account.model.BankCard;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardRepository extends JpaRepository<BankCard, Long> {
    java.util.Optional<BankCard> findByAccountId(String accountId);
}
