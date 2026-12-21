package com.krachelfahd.feesfx.dto;

import com.krachelfahd.feesfx.model.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public final class FxDtos {
    private FxDtos() {}
    public record ConversionRequest(@NotNull @DecimalMin("0.00") @Digits(integer=17, fraction=2) BigDecimal amount,
                                    @NotNull Currency from, @NotNull Currency to) {}
    public record ConversionResponse(BigDecimal amount, Currency from, Currency to, BigDecimal convertedAmount) {}
    public record FeeRequest(@NotNull FeeType type,
                             @NotNull @DecimalMin("0.00") @Digits(integer=17, fraction=2) BigDecimal amount,
                             @NotNull Currency currency) {}
    public record FeeResponse(String ruleCode, FeeType type, Currency currency, BigDecimal amount,
                              BigDecimal fee, BigDecimal total) {}
}
