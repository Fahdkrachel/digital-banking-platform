package com.krachelfahd.account.controller;

import com.krachelfahd.account.dto.AccountDtos.*;
import com.krachelfahd.account.model.AccountStatus;
import com.krachelfahd.account.model.AccountType;
import com.krachelfahd.account.model.CardType;
import com.krachelfahd.account.model.Currency;
import com.krachelfahd.account.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccountController.class)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService service;

    private AccountResponse sampleAccount(AccountStatus status) {
        return new AccountResponse(
                "ACC-1",
                "MA6400011122233344455566",
                1L,
                AccountType.ESSENTIEL,
                Currency.MAD,
                new BigDecimal("500.00"),
                new BigDecimal("500.00"),
                new BigDecimal("0.00"),
                new BigDecimal("3000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("20000.00"),
                status
        );
    }

    @Test
    void createCustomer_returnsCreated() throws Exception {
        when(service.createCustomer(any(CreateCustomer.class)))
                .thenReturn(new CustomerResponse(1L, "Ali", "ali@kbank.ma", "AG01"));

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ali",
                                  "email": "ali@kbank.ma",
                                  "branchCode": "AG01"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("ali@kbank.ma"));
    }

    @Test
    void createCustomer_returnsBadRequestWhenEmailInvalid() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Ali",
                                  "email": "not-an-email",
                                  "branchCode": "AG01"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createAccount_returnsCreated() throws Exception {
        when(service.createAccount(any(CreateAccount.class)))
                .thenReturn(sampleAccount(AccountStatus.ACTIF));

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": 1,
                                  "iban": "MA6400011122233344455566",
                                  "type": "ESSENTIEL",
                                  "currency": "MAD",
                                  "openingDeposit": 500.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("ACC-1"))
                .andExpect(jsonPath("$.status").value("ACTIF"));
    }

    @Test
    void createAccount_returnsBadRequestWhenDepositHasThreeDecimals() throws Exception {
        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": 1,
                                  "iban": "MA6400011122233344455566",
                                  "type": "ESSENTIEL",
                                  "currency": "MAD",
                                  "openingDeposit": 500.123
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listAccounts_returnsOk() throws Exception {
        when(service.listAccounts()).thenReturn(List.of(sampleAccount(AccountStatus.ACTIF)));

        mockMvc.perform(get("/api/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ACC-1"));
    }

    @Test
    void getAccount_returnsOk() throws Exception {
        when(service.getAccount("ACC-1")).thenReturn(sampleAccount(AccountStatus.ACTIF));

        mockMvc.perform(get("/api/accounts/ACC-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.iban").value("MA6400011122233344455566"));
    }

    @Test
    void getAccount_returnsNotFoundWhenServiceThrows() throws Exception {
        when(service.getAccount("ACC-404"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte introuvable"));

        mockMvc.perform(get("/api/accounts/ACC-404"))
                .andExpect(status().isNotFound());
    }

    @Test
    void byCustomer_returnsOk() throws Exception {
        when(service.byCustomer(1L)).thenReturn(List.of(sampleAccount(AccountStatus.ACTIF)));

        mockMvc.perform(get("/api/customers/1/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerId").value(1));
    }

    @Test
    void changeLimits_returnsOk() throws Exception {
        when(service.changeLimits(eq("ACC-1"), any(ChangeLimits.class)))
                .thenReturn(sampleAccount(AccountStatus.ACTIF));

        mockMvc.perform(patch("/api/accounts/ACC-1/limits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "withdrawalLimit": 2000.00,
                                  "cardLimit": 5000.00,
                                  "transferLimit": 10000.00
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("ACC-1"));
    }

    @Test
    void closeAccount_returnsOk() throws Exception {
        when(service.closeAccount("ACC-1")).thenReturn(sampleAccount(AccountStatus.CLOTURE));

        mockMvc.perform(post("/api/accounts/ACC-1/close"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOTURE"));
    }

    @Test
    void createCard_returnsCreated() throws Exception {
        when(service.createCard(eq("ACC-1"), any(CreateCard.class)))
                .thenReturn(new CardResponse(10L, "ACC-1", CardType.CLASSIC, "1234", true));

        mockMvc.perform(post("/api/accounts/ACC-1/card")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CLASSIC",
                                  "lastFour": "1234"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.lastFour").value("1234"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void createCard_returnsBadRequestWhenLastFourInvalid() throws Exception {
        mockMvc.perform(post("/api/accounts/ACC-1/card")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CLASSIC",
                                  "lastFour": "12AB"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
