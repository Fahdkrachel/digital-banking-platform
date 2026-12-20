package com.krachelfahd.account.dto;

import com.krachelfahd.account.model.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public final class AccountDtos {
    private AccountDtos() {}
    public record CreateCustomer(@NotBlank String name, @Email @NotBlank String email,
                                 @NotBlank String branchCode) {}
    public record CustomerResponse(Long id, String name, String email, String branchCode) {}
    public record CreateAccount(@NotNull Long customerId, @NotBlank String iban,
                                @NotNull AccountType type, @NotNull Currency currency,
                                @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal openingDeposit) {}
    public record AccountResponse(String id, String iban, Long customerId, AccountType type,
                                  Currency currency, BigDecimal bookBalance, BigDecimal availableBalance,
                                  BigDecimal reservedAmount, BigDecimal withdrawalLimit,
                                  BigDecimal cardLimit, BigDecimal transferLimit, AccountStatus status) {}
    public record ChangeLimits(@NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal withdrawalLimit,
                               @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal cardLimit,
                               @NotNull @DecimalMin("0.00") @Digits(integer = 17, fraction = 2) BigDecimal transferLimit) {}
    public record CreateCard(@NotNull CardType type, @NotBlank @Pattern(regexp = "[0-9]{4}") String lastFour) {}
    public record CardResponse(Long id, String accountId, CardType type, String lastFour, boolean active) {}
}
