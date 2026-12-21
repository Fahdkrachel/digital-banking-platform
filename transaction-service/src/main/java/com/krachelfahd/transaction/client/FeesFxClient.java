package com.krachelfahd.transaction.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@FeignClient(name="feesFxClient", url="${clients.fees.url}")
public interface FeesFxClient {
    @PostMapping("/api/fees/calculate") FeeResponse calculate(@RequestBody FeeRequest request);
    @PostMapping("/api/fx/convert") ConversionResponse convert(@RequestBody ConversionRequest request);
    record FeeRequest(String type, BigDecimal amount, String currency) {}
    record FeeResponse(String ruleCode, BigDecimal fee, BigDecimal total) {}
    record ConversionRequest(BigDecimal amount, String from, String to) {}
    record ConversionResponse(BigDecimal convertedAmount) {}
}
