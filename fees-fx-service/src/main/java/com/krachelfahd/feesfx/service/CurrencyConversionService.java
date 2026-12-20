package com.krachelfahd.feesfx.service;

import com.krachelfahd.feesfx.model.Currency;
import com.krachelfahd.feesfx.repository.ExchangeRateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Transactional(readOnly = true)
public class CurrencyConversionService {
    private final ExchangeRateRepository rates;
    public CurrencyConversionService(ExchangeRateRepository rates) { this.rates = rates; }

    public BigDecimal convert(BigDecimal amount, Currency from, Currency to) {
        if (from == to) return amount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal fromRate = rate(from);
        BigDecimal toRate = rate(to);
        return amount.multiply(fromRate).divide(toRate, 2, RoundingMode.HALF_UP);
    }
    private BigDecimal rate(Currency currency) {
        return rates.findById(currency).orElseThrow(() -> new IllegalStateException("Taux indisponible : " + currency))
                .getMadPerUnit();
    }
}
