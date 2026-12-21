package com.krachelfahd.feesfx.controller;

import com.krachelfahd.feesfx.dto.FxDtos.*;
import com.krachelfahd.feesfx.service.CurrencyConversionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fx")
public class ExchangeRateController {
    private final CurrencyConversionService conversion;
    public ExchangeRateController(CurrencyConversionService conversion) { this.conversion = conversion; }

    @PostMapping("/convert")
    public ConversionResponse convert(@Valid @RequestBody ConversionRequest request) {
        return new ConversionResponse(request.amount(), request.from(), request.to(),
                conversion.convert(request.amount(), request.from(), request.to()));
    }
}
