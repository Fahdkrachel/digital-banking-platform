package com.krachelfahd.feesfx.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "fx_exchange_rates")
public class ExchangeRate {
    @Id @Enumerated(EnumType.STRING) private Currency currency;
    @Column(name = "mad_per_unit", precision = 19, scale = 8, nullable = false)
    private BigDecimal madPerUnit;

    protected ExchangeRate() {}
    public ExchangeRate(Currency currency, BigDecimal madPerUnit) {
        this.currency = currency; this.madPerUnit = madPerUnit;
    }
    public Currency getCurrency() { return currency; }
    public BigDecimal getMadPerUnit() { return madPerUnit; }
}
