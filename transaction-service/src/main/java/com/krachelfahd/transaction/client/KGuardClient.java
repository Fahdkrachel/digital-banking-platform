package com.krachelfahd.transaction.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@FeignClient(name="kguardClient",url="${clients.kguard.url}")
public interface KGuardClient {
    @PostMapping("/api/risks") Assessment assess(@RequestBody Request request);
    @GetMapping("/api/risks/{id}") Assessment get(@PathVariable("id") String id);
    record Request(String transactionId,String accountId,String beneficiary,String operationType,
                   BigDecimal amountMad,String location,String usualLocation) {}
    record Assessment(String transactionId,int score,String level,String reviewStatus,String signals) {}
}
