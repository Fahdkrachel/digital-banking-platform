package com.krachelfahd.kguard.dto;

import com.krachelfahd.kguard.model.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;

public final class RiskDtos {
    private RiskDtos() {}
    public record Assess(@NotBlank String transactionId,@NotBlank String accountId,String beneficiary,
                         @NotBlank String operationType,
                         @NotNull @DecimalMin("0.01") @Digits(integer=17,fraction=2) BigDecimal amountMad,
                         String location,String usualLocation) {}
    public record Review(boolean approved,@NotBlank String reason) {}
    public record Assessment(String transactionId,String accountId,String beneficiary,String operationType,
                             BigDecimal amountMad,int score,RiskLevel level,ReviewStatus reviewStatus,
                             String signals,Instant createdAt,Instant reviewedAt,String reviewReason) {}
}
