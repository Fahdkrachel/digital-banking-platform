package com.krachelfahd.kguard.controller;

import com.krachelfahd.kguard.dto.RiskDtos.*;
import com.krachelfahd.kguard.model.ReviewStatus;
import com.krachelfahd.kguard.model.RiskLevel;
import com.krachelfahd.kguard.service.RiskAssessmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RiskController.class)
class RiskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RiskAssessmentService service;

    private Assessment sample(RiskLevel level, ReviewStatus status) {
        return new Assessment(
                "TXN-1", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), level == RiskLevel.LOW ? 10 : level == RiskLevel.MODERATE ? 40 : 80,
                level, status, "signals", Instant.parse("2026-01-15T12:00:00Z"), null, null
        );
    }

    @Test
    void assess_returnsOk() throws Exception {
        when(service.assess(any(Assess.class))).thenReturn(sample(RiskLevel.MODERATE, ReviewStatus.AWAITING_CONFIRMATION));

        mockMvc.perform(post("/api/risks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId": "TXN-1",
                                  "accountId": "ACC-1",
                                  "beneficiary": "Salma",
                                  "operationType": "NATIONAL_TRANSFER",
                                  "amountMad": 1000.00,
                                  "location": "Casablanca",
                                  "usualLocation": "Casablanca"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("TXN-1"))
                .andExpect(jsonPath("$.level").value("MODERATE"))
                .andExpect(jsonPath("$.reviewStatus").value("AWAITING_CONFIRMATION"));
    }

    @Test
    void assess_returnsBadRequestWhenInvalid() throws Exception {
        mockMvc.perform(post("/api/risks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId": " ",
                                  "accountId": "ACC-1",
                                  "operationType": "NATIONAL_TRANSFER",
                                  "amountMad": 0.00
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_pending_andGet_returnOk() throws Exception {
        when(service.list()).thenReturn(List.of(sample(RiskLevel.LOW, ReviewStatus.NORMAL)));
        when(service.pending()).thenReturn(List.of(sample(RiskLevel.HIGH, ReviewStatus.AWAITING_REVIEW)));
        when(service.get("TXN-1")).thenReturn(sample(RiskLevel.LOW, ReviewStatus.NORMAL));

        mockMvc.perform(get("/api/risks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transactionId").value("TXN-1"));

        mockMvc.perform(get("/api/risks/pending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reviewStatus").value("AWAITING_REVIEW"));

        mockMvc.perform(get("/api/risks/TXN-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value("LOW"));
    }

    @Test
    void get_returnsNotFoundWhenMissing() throws Exception {
        when(service.get("TXN-404"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Évaluation introuvable"));

        mockMvc.perform(get("/api/risks/TXN-404"))
                .andExpect(status().isNotFound());
    }

    @Test
    void confirm_andReview_delegateWithExpectedFlag() throws Exception {
        when(service.review(eq("TXN-1"), any(Review.class), eq(true)))
                .thenReturn(sample(RiskLevel.MODERATE, ReviewStatus.APPROVED));
        when(service.review(eq("TXN-1"), any(Review.class), eq(false)))
                .thenReturn(sample(RiskLevel.HIGH, ReviewStatus.REJECTED));

        mockMvc.perform(post("/api/risks/TXN-1/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "approved": true, "reason": "Client OK" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"));

        mockMvc.perform(post("/api/risks/TXN-1/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "approved": false, "reason": "Fraude" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("REJECTED"));
    }

    @Test
    void confirm_returnsBadRequestWhenReasonBlank() throws Exception {
        mockMvc.perform(post("/api/risks/TXN-1/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "approved": true, "reason": "   " }
                                """))
                .andExpect(status().isBadRequest());
    }
}
