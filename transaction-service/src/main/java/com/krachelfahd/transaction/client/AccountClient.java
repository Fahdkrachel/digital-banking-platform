package com.krachelfahd.transaction.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@FeignClient(name="accountClient", url="${clients.account.url}")
public interface AccountClient {
    @GetMapping("/api/accounts/{id}") Account get(@PathVariable("id") String id);
    @PostMapping("/api/movements/reserve") MovementResult reserve(@RequestBody Reserve request);
    @PostMapping("/api/movements/{id}/{state}") MovementResult transition(@PathVariable("id") String id, @PathVariable("state") String state);
    record MovementResult(String transactionId, String state) {}
    record Reserve(String transactionId, String accountId, String destinationAccountId, String counterparty,
                   String operationType, String currency, String destinationCurrency, BigDecimal amount,
                   BigDecimal fees, BigDecimal amountMad, BigDecimal destinationAmount, boolean credit,
                   boolean duplicateConfirmed) {}
    record Account(String id, String customerId, String type, String currency, String status,
                   BigDecimal availableBalance, BigDecimal transferLimit, BigDecimal cardLimit,
                   BigDecimal withdrawalLimit) {}
}
