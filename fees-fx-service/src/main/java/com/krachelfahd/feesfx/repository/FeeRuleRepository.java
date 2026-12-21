package com.krachelfahd.feesfx.repository;

import com.krachelfahd.feesfx.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FeeRuleRepository extends JpaRepository<FeeRule, String> {
    List<FeeRule> findByTypeAndCurrency(FeeType type, Currency currency);
}
