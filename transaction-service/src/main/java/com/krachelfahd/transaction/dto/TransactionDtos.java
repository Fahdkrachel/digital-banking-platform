package com.krachelfahd.transaction.dto;

import com.krachelfahd.transaction.model.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

public final class TransactionDtos {
    private TransactionDtos() {}
    public record Create(@NotNull TransactionType type, @NotBlank String accountId,
                         String destinationAccountId, String beneficiary,
                         @NotNull @DecimalMin(value="0.01") @Digits(integer=15, fraction=2) BigDecimal amount,
                         @NotNull Currency currency, @NotBlank String reference, boolean duplicateConfirmed) {}
    public record Reason(@NotBlank String reason) {}
    public record View(String id, TransactionType type, String accountId, String destinationAccountId,
                       String beneficiary, BigDecimal amount, Currency currency, BigDecimal fees,
                       String reference, TransactionStatus status, String reason, Instant createdAt,
                       Instant updatedAt) {}
}
