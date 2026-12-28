package com.krachelfahd.feesfx.controller;

import com.krachelfahd.feesfx.dto.FxDtos.*;
import com.krachelfahd.feesfx.service.FeeCalculationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fees")
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
public class FeeController {
    private final FeeCalculationService fees;
    public FeeController(FeeCalculationService fees) { this.fees = fees; }

    @PostMapping("/calculate")
    public FeeResponse calculate(@Valid @RequestBody FeeRequest request) {
        return fees.calculate(request);
    }
}
