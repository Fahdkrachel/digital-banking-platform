package com.krachelfahd.account.dto;

import com.krachelfahd.account.model.Currency;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public final class MovementDtos {
    private MovementDtos() {}
    public record Reserve(@NotBlank String transactionId, @NotBlank String accountId,
                          String destinationAccountId, String counterparty, @NotBlank String operationType,
                          @NotNull Currency currency, Currency destinationCurrency,
                          @NotNull @DecimalMin("0.01") @Digits(integer=17,fraction=2) BigDecimal amount,
                          @NotNull @DecimalMin("0") @Digits(integer=17,fraction=2) BigDecimal fees,
                          @NotNull @DecimalMin("0.01") @Digits(integer=17,fraction=2) BigDecimal amountMad,
                          @DecimalMin("0.01") @Digits(integer=17,fraction=2) BigDecimal destinationAmount,
                          boolean credit, boolean duplicateConfirmed) {}
    public record Result(String transactionId, String state) {}
}
