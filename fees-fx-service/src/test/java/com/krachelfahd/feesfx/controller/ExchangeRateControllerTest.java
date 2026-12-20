package com.krachelfahd.feesfx.controller;

import com.krachelfahd.feesfx.model.Currency;
import com.krachelfahd.feesfx.service.CurrencyConversionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ExchangeRateController.class)
class ExchangeRateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CurrencyConversionService conversion;

    @Test
    void convert_returnsOkWithConvertedAmount() throws Exception {
        when(conversion.convert(new BigDecimal("100.00"), Currency.EUR, Currency.MAD))
                .thenReturn(new BigDecimal("1080.00"));

        mockMvc.perform(post("/api/fx/convert")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 100.00,
                                  "from": "EUR",
                                  "to": "MAD"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(100.00))
                .andExpect(jsonPath("$.from").value("EUR"))
                .andExpect(jsonPath("$.to").value("MAD"))
                .andExpect(jsonPath("$.convertedAmount").value(1080.00));
    }

    @Test
    void convert_returnsBadRequestWhenAmountNegative() throws Exception {
        mockMvc.perform(post("/api/fx/convert")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": -10.00,
                                  "from": "EUR",
                                  "to": "MAD"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void convert_returnsBadRequestWhenAmountHasThreeDecimals() throws Exception {
        mockMvc.perform(post("/api/fx/convert")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 10.123,
                                  "from": "EUR",
                                  "to": "MAD"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void convert_returnsBadRequestWhenCurrencyMissing() throws Exception {
        mockMvc.perform(post("/api/fx/convert")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "amount": 10.00,
                                  "from": "EUR"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
