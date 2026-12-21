package com.krachelfahd.feesfx.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "fx_fee_rules")
public class FeeRule {
    @Id private String code;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private FeeType type;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Currency currency;
    @Column(precision = 19, scale = 2) private BigDecimal lowerExclusive;
    @Column(precision = 19, scale = 2) private BigDecimal upperInclusive;
    @Column(precision = 19, scale = 2, nullable = false) private BigDecimal fixedFee;
    @Column(precision = 12, scale = 6, nullable = false) private BigDecimal rate;
    @Column(precision = 19, scale = 2) private BigDecimal minimum;
    @Column(precision = 19, scale = 2) private BigDecimal maximum;

    protected FeeRule() {}
    public FeeRule(String code, FeeType type, Currency currency, BigDecimal lowerExclusive,
                   BigDecimal upperInclusive, BigDecimal fixedFee, BigDecimal rate,
                   BigDecimal minimum, BigDecimal maximum) {
        this.code = code; this.type = type; this.currency = currency;
        this.lowerExclusive = lowerExclusive; this.upperInclusive = upperInclusive;
        this.fixedFee = fixedFee; this.rate = rate; this.minimum = minimum; this.maximum = maximum;
    }
    public boolean matches(BigDecimal amount) {
        return (lowerExclusive == null || amount.compareTo(lowerExclusive) > 0)
                && (upperInclusive == null || amount.compareTo(upperInclusive) <= 0);
    }
    public String getCode() { return code; }
    public FeeType getType() { return type; }
    public Currency getCurrency() { return currency; }
    public BigDecimal getFixedFee() { return fixedFee; }
    public BigDecimal getRate() { return rate; }
    public BigDecimal getMinimum() { return minimum; }
    public BigDecimal getMaximum() { return maximum; }
}
