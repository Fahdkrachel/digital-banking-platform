package com.krachelfahd.transaction.controller;

import com.krachelfahd.transaction.dto.TransactionDtos.Create;
import com.krachelfahd.transaction.dto.TransactionDtos.View;
import com.krachelfahd.transaction.model.Currency;
import com.krachelfahd.transaction.model.TransactionStatus;
import com.krachelfahd.transaction.model.TransactionType;
import com.krachelfahd.transaction.service.TransactionService;
import feign.FeignException;
import feign.Request;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.axonframework.commandhandling.CommandExecutionException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransactionController.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransactionService service;

    private View sampleView() {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        return new View(
                "TXN-1", TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, BigDecimal.ZERO,
                "REF-1", TransactionStatus.PENDING, null, now, now
        );
    }

    private Request dummyRequest() {
        return Request.create(Request.HttpMethod.POST, "/api/movements/reserve", Map.of(), null, null, null);
    }

    @Test
    void create_returnsCreatedWithIdAndPendingStatus() throws Exception {
        when(service.create(any(Create.class))).thenReturn("TXN-1");

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CASH_DEPOSIT",
                                  "accountId": "ACC-1",
                                  "amount": 100.00,
                                  "currency": "MAD",
                                  "reference": "REF-1",
                                  "duplicateConfirmed": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("TXN-1"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void create_returnsBadRequestWhenAmountInvalidOrFieldsMissing() throws Exception {
        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CASH_DEPOSIT",
                                  "accountId": "ACC-1",
                                  "amount": 0.00,
                                  "currency": "MAD",
                                  "reference": "REF-1",
                                  "duplicateConfirmed": false
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CASH_DEPOSIT",
                                  "accountId": " ",
                                  "amount": 10.123,
                                  "currency": "MAD",
                                  "reference": " "
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_andGet_returnOk() throws Exception {
        when(service.list(null)).thenReturn(List.of(sampleView()));
        when(service.list("ACC-1")).thenReturn(List.of(sampleView()));
        when(service.get("TXN-1")).thenReturn(sampleView());

        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("TXN-1"));

        mockMvc.perform(get("/api/transactions").param("accountId", "ACC-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accountId").value("ACC-1"));

        mockMvc.perform(get("/api/transactions/TXN-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void lifecycleEndpoints_returnNoContent() throws Exception {
        mockMvc.perform(post("/api/transactions/TXN-1/complete"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/transactions/TXN-1/fail")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "TIMEOUT" }
                                """))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/transactions/TXN-1/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "USER" }
                                """))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/transactions/TXN-1/reverse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "DISPUTE" }
                                """))
                .andExpect(status().isNoContent());

        verify(service).complete("TXN-1");
        verify(service).fail("TXN-1", "TIMEOUT");
        verify(service).cancel("TXN-1", "USER");
        verify(service).reverse("TXN-1", "DISPUTE");
    }

    @Test
    void fail_returnsBadRequestWhenReasonBlank() throws Exception {
        mockMvc.perform(post("/api/transactions/TXN-1/fail")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "reason": "   " }
                                """))
                .andExpect(status().isBadRequest());
    }

    // --- TransactionExceptionHandler coverage ---

    @Test
    void create_mapsCircuitOpenToServiceUnavailable() throws Exception {
        CallNotPermittedException ex = CallNotPermittedException.createCallNotPermittedException(
                CircuitBreaker.ofDefaults("accountQueries")
        );
        when(service.create(any(Create.class))).thenThrow(ex);

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CASH_DEPOSIT",
                                  "accountId": "ACC-1",
                                  "amount": 100.00,
                                  "currency": "MAD",
                                  "reference": "REF-1",
                                  "duplicateConfirmed": false
                                }
                                """))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void create_mapsFeign4xxToSameStatusAnd5xxToServiceUnavailable() throws Exception {
        FeignException notFound = new FeignException.NotFound("missing", dummyRequest(), null, Map.of());
        when(service.create(any(Create.class))).thenThrow(notFound);

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CASH_DEPOSIT",
                                  "accountId": "ACC-1",
                                  "amount": 100.00,
                                  "currency": "MAD",
                                  "reference": "REF-1",
                                  "duplicateConfirmed": false
                                }
                                """))
                .andExpect(status().isNotFound());

        FeignException serverErr = new FeignException.InternalServerError("boom", dummyRequest(), null, Map.of());
        when(service.create(any(Create.class))).thenThrow(serverErr);

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "CASH_DEPOSIT",
                                  "accountId": "ACC-1",
                                  "amount": 100.00,
                                  "currency": "MAD",
                                  "reference": "REF-2",
                                  "duplicateConfirmed": false
                                }
                                """))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void complete_mapsIllegalStateAndCommandExecutionToConflict() throws Exception {
        doThrow(new IllegalStateException("Transition interdite")).when(service).complete("TXN-1");

        mockMvc.perform(post("/api/transactions/TXN-1/complete"))
                .andExpect(status().isConflict());

        doThrow(new CommandExecutionException("Axon error", null)).when(service).complete("TXN-2");

        mockMvc.perform(post("/api/transactions/TXN-2/complete"))
                .andExpect(status().isConflict());
    }
}
