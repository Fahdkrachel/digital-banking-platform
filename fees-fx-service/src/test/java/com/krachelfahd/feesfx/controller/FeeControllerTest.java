package com.krachelfahd.feesfx.controller;

import com.krachelfahd.feesfx.dto.FxDtos.FeeRequest;
import com.krachelfahd.feesfx.dto.FxDtos.FeeResponse;
import com.krachelfahd.feesfx.model.Currency;
import com.krachelfahd.feesfx.model.FeeType;
import com.krachelfahd.feesfx.service.FeeCalculationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FeeController.class)
class FeeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FeeCalculationService fees;

    @Test
    void calculate_returnsOkWithFeeResponse() throws Exception {
        when(fees.calculate(any(FeeRequest.class)))
                .thenReturn(new FeeResponse(
                        "NATIONAL_1",
                        FeeType.NATIONAL_TRANSFER,
                        Currency.MAD,
                        new BigDecimal("1000.00"),
                        new BigDecimal("3.00"),
                        new BigDecimal("1003.00")
                ));

        mockMvc.perform(post("/api/fees/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "NATIONAL_TRANSFER",
                                  "amount": 1000.00,
                                  "currency": "MAD"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleCode").value("NATIONAL_1"))
                .andExpect(jsonPath("$.fee").value(3.00))
                .andExpect(jsonPath("$.total").value(1003.00));
    }

    @Test
    void calculate_returnsBadRequestWhenTypeMissing() throws Exception {
        mockMvc.perform(post("/api/fees/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 1000.00,
                                  "currency": "MAD"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void calculate_returnsBadRequestWhenAmountNegative() throws Exception {
        mockMvc.perform(post("/api/fees/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "NATIONAL_TRANSFER",
                                  "amount": -5.00,
                                  "currency": "MAD"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void calculate_returnsBadRequestWhenAmountHasThreeDecimals() throws Exception {
        mockMvc.perform(post("/api/fees/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "NATIONAL_TRANSFER",
                                  "amount": 100.999,
                                  "currency": "MAD"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
