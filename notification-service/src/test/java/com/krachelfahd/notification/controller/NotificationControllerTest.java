package com.krachelfahd.notification.controller;

import com.krachelfahd.notification.dto.NotificationDtos.Response;
import com.krachelfahd.notification.dto.NotificationDtos.Send;
import com.krachelfahd.notification.model.NotificationStatus;
import com.krachelfahd.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService service;

    private Response sample(NotificationStatus status) {
        return new Response(
                "N-1", "client@kbank.ma", "Sujet", "Corps",
                status, 0, Instant.parse("2026-01-15T12:00:00Z"), null, null
        );
    }

    @Test
    void send_returnsAccepted() throws Exception {
        when(service.enqueue(any(Send.class))).thenReturn(sample(NotificationStatus.PENDING));

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "client@kbank.ma",
                                  "subject": "Sujet",
                                  "body": "Corps"
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value("N-1"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void send_returnsBadRequestWhenRecipientInvalidOrFieldsBlank() throws Exception {
        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "recipient": "not-an-email",
                                  "subject": " ",
                                  "body": ""
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_andGet_returnOk() throws Exception {
        when(service.list()).thenReturn(List.of(sample(NotificationStatus.SENT)));
        when(service.get("N-1")).thenReturn(sample(NotificationStatus.SENT));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("N-1"));

        mockMvc.perform(get("/api/notifications/N-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"));
    }

    @Test
    void get_returnsNotFoundWhenMissing() throws Exception {
        when(service.get("N-404"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification introuvable"));

        mockMvc.perform(get("/api/notifications/N-404"))
                .andExpect(status().isNotFound());
    }

    @Test
    void retry_returnsOkWithPendingStatus() throws Exception {
        when(service.retry("N-1")).thenReturn(sample(NotificationStatus.PENDING));

        mockMvc.perform(post("/api/notifications/N-1/retry"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }
}
